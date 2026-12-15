package com.kidplan.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.kidplan.app.model.ParentVueSyncConfig
import com.kidplan.app.parentvue.ParentVueConnectionTestResult
import com.kidplan.app.ui.theme.BadgeBreakBg
import com.kidplan.app.ui.theme.BadgeBreakFg
import com.kidplan.app.ui.theme.BadgeProjectBg
import com.kidplan.app.ui.theme.BadgeProjectFg
import com.kidplan.app.ui.theme.BadgeTestBg
import com.kidplan.app.ui.theme.BadgeTestFg

private val PARENTVUE_INTERVAL_OPTIONS = listOf(2L to "2 hrs", 6L to "6 hrs", 12L to "12 hrs", 24L to "Daily")

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParentVueConfigDialog(
  currentConfig: ParentVueSyncConfig,
  hasExistingPasswordForCurrentUser: Boolean,
  isTesting: Boolean,
  testResult: ParentVueConnectionTestResult?,
  onTestConnection: (portalUrl: String, username: String, password: String) -> Unit,
  onSaveAccount: (
    portalUrl: String,
    username: String,
    password: String,
    autoSyncEnabled: Boolean,
    syncIntervalHours: Long,
    syncClasses: Boolean,
    syncAssignments: Boolean,
    syncCalendar: Boolean,
    syncMessages: Boolean,
  ) -> Unit,
  onDisconnect: () -> Unit,
  onDismiss: () -> Unit,
) {
  var portalUrl by remember(currentConfig) {
    mutableStateOf(currentConfig.portalUrl.ifBlank { ParentVueSyncConfig.DEFAULT_LCPS_PORTAL_URL })
  }
  var username by remember(currentConfig) { mutableStateOf(currentConfig.username) }
  var password by remember(currentConfig) { mutableStateOf("") }
  var showPassword by remember { mutableStateOf(false) }
  var autoSyncEnabled by remember(currentConfig) { mutableStateOf(currentConfig.autoSyncEnabled) }
  var syncIntervalHours by remember(currentConfig) { mutableLongStateOf(currentConfig.syncIntervalHours) }
  var syncClasses by remember(currentConfig) { mutableStateOf(currentConfig.syncClasses) }
  var syncAssignments by remember(currentConfig) { mutableStateOf(currentConfig.syncAssignments) }
  var syncCalendar by remember(currentConfig) { mutableStateOf(currentConfig.syncCalendar) }
  var syncMessages by remember(currentConfig) { mutableStateOf(currentConfig.syncMessages) }

  val keepingSavedPassword = hasExistingPasswordForCurrentUser &&
    username.trim().equals(currentConfig.username.trim(), ignoreCase = true)
  val hasValidCredentials = portalUrl.isNotBlank() &&
    username.isNotBlank() &&
    (password.isNotBlank() || keepingSavedPassword)

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Default.School,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = if (currentConfig.isConfigured) "Update LCPS ParentVUE" else "Connect LCPS ParentVUE",
          fontWeight = FontWeight.Bold,
        )
      }
    },
    text = {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = BadgeProjectBg.copy(alpha = 0.7f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Icon(
              imageVector = Icons.Default.Lock,
              contentDescription = null,
              tint = BadgeProjectFg,
              modifier = Modifier.size(16.dp),
            )
            Text(
              text = "Encrypted locally with Android Keystore (AES-256). Connects directly from your phone to portal.lcps.org.",
              style = MaterialTheme.typography.labelSmall,
              color = BadgeProjectFg,
            )
          }
        }

        OutlinedTextField(
          value = portalUrl,
          onValueChange = { portalUrl = it },
          label = { Text("District Portal URL *") },
          placeholder = { Text("https://portal.lcps.org") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
          value = username,
          onValueChange = { username = it },
          label = { Text("ParentVUE Username *") },
          placeholder = { Text("Your LCPS ParentVUE login") },
          singleLine = true,
          modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
          value = password,
          onValueChange = { password = it },
          label = {
            Text(if (keepingSavedPassword) "Password (leave blank to keep saved)" else "ParentVUE Password *")
          },
          singleLine = true,
          visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
          trailingIcon = {
            IconButton(onClick = { showPassword = !showPassword }) {
              Icon(
                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                contentDescription = if (showPassword) "Hide password" else "Show password",
              )
            }
          },
          modifier = Modifier.fillMaxWidth(),
        )

        Text(
          text = "What to Sync from ParentVUE",
          style = MaterialTheme.typography.labelLarge,
          fontWeight = FontWeight.SemiBold,
        )
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          FilterChip(
            selected = syncClasses,
            onClick = { syncClasses = !syncClasses },
            label = { Text("Class Schedule") },
          )
          FilterChip(
            selected = syncAssignments,
            onClick = { syncAssignments = !syncAssignments },
            label = { Text("Assignments") },
          )
          FilterChip(
            selected = syncCalendar,
            onClick = { syncCalendar = !syncCalendar },
            label = { Text("School Calendar") },
          )
          FilterChip(
            selected = syncMessages,
            onClick = { syncMessages = !syncMessages },
            label = { Text("Teacher Messages") },
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
              text = "Background Auto-Sync",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.SemiBold,
            )
            Text(
              text = "Automatically refreshes classes, assignments, and calendar dates.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = autoSyncEnabled,
            onCheckedChange = { autoSyncEnabled = it },
          )
        }

        if (autoSyncEnabled) {
          FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PARENTVUE_INTERVAL_OPTIONS.forEach { (hours, label) ->
              FilterChip(
                selected = syncIntervalHours == hours,
                onClick = { syncIntervalHours = hours },
                label = { Text(label) },
              )
            }
          }
        }

        if (testResult != null) {
          Surface(
            shape = RoundedCornerShape(10.dp),
            color = if (testResult.success) BadgeBreakBg else BadgeTestBg,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = if (testResult.success) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = if (testResult.success) BadgeBreakFg else BadgeTestFg,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = testResult.message,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (testResult.success) BadgeBreakFg else BadgeTestFg,
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedButton(
            onClick = { onTestConnection(portalUrl, username, password) },
            enabled = hasValidCredentials && !isTesting,
            modifier = Modifier.weight(1f),
          ) {
            if (isTesting) {
              CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
              Spacer(modifier = Modifier.width(6.dp))
              Text("Testing...")
            } else {
              Text("Test Login")
            }
          }

          Button(
            onClick = {
              onSaveAccount(
                portalUrl.trim(),
                username.trim(),
                password.trim(),
                autoSyncEnabled,
                syncIntervalHours,
                syncClasses,
                syncAssignments,
                syncCalendar,
                syncMessages,
              )
              onDismiss()
            },
            enabled = hasValidCredentials && !isTesting,
            modifier = Modifier.weight(1.3f),
          ) {
            Text(if (currentConfig.isConfigured) "Update & Sync" else "Save & Sync")
          }
        }
      }
    },
    confirmButton = {},
    dismissButton = {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        if (currentConfig.isConfigured) {
          TextButton(
            onClick = {
              onDisconnect()
              onDismiss()
            },
          ) {
            Text("Disconnect", color = MaterialTheme.colorScheme.error)
          }
        } else {
          Spacer(modifier = Modifier.width(1.dp))
        }
        TextButton(onClick = onDismiss) {
          Text("Cancel")
        }
      }
    },
  )
}
