package com.kidplan.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.kidplan.app.email.ImapConnectionTestResult
import com.kidplan.app.model.EmailProviderPreset
import com.kidplan.app.model.EmailSyncConfig
import com.kidplan.app.ui.theme.BadgeBreakBg
import com.kidplan.app.ui.theme.BadgeBreakFg
import com.kidplan.app.ui.theme.BadgeProjectBg
import com.kidplan.app.ui.theme.BadgeProjectFg
import com.kidplan.app.ui.theme.BadgeTestBg
import com.kidplan.app.ui.theme.BadgeTestFg

private val SYNC_INTERVAL_OPTIONS = listOf(2L to "2 hrs", 6L to "6 hrs", 12L to "12 hrs", 24L to "Daily")

@Composable
fun InitialEmailSetupScreen(
  initialConfig: EmailSyncConfig,
  isTesting: Boolean,
  testResult: ImapConnectionTestResult?,
  onTestConnection: (email: String, host: String, port: Int, appPassword: String) -> Unit,
  onSaveAccount: (
    email: String,
    provider: EmailProviderPreset,
    host: String,
    port: Int,
    appPassword: String,
    autoSyncEnabled: Boolean,
    syncIntervalHours: Long,
  ) -> Unit,
  onSkip: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier
      .fillMaxSize()
      .padding(16.dp),
    contentAlignment = Alignment.Center,
  ) {
    Card(
      modifier = Modifier
        .widthIn(max = 560.dp)
        .fillMaxWidth(),
      shape = RoundedCornerShape(24.dp),
      colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    ) {
      Column(
        modifier = Modifier
          .verticalScroll(rememberScrollState())
          .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(46.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Text(
                text = "KP",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onPrimary,
              )
            }
          }
          Column {
            Text(
              text = "Welcome to KidPlan",
              style = MaterialTheme.typography.titleLarge,
              fontWeight = FontWeight.ExtraBold,
            )
            Text(
              text = "Choose which email to auto-sync for school updates",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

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
              text = "Private & On-Device: Emails sync directly over encrypted IMAP, credentials stay in Android Keystore, and Gemini Nano parses school tasks locally on your device.",
              style = MaterialTheme.typography.labelSmall,
              color = BadgeProjectFg,
            )
          }
        }

        EmailAccountFormBody(
          initialConfig = initialConfig,
          hasExistingPasswordForInitialEmail = false,
          isTesting = isTesting,
          testResult = testResult,
          onTestConnection = onTestConnection,
          primaryButtonLabel = "Save & Start Auto-Sync",
          onSave = onSaveAccount,
        )

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Center,
        ) {
          TextButton(onClick = onSkip) {
            Text("Skip for now — I'll set up email later in Settings")
          }
        }
      }
    }
  }
}

@Composable
fun UpdateEmailAccountDialog(
  currentConfig: EmailSyncConfig,
  hasExistingPasswordForCurrentEmail: Boolean,
  isTesting: Boolean,
  testResult: ImapConnectionTestResult?,
  onTestConnection: (email: String, host: String, port: Int, appPassword: String) -> Unit,
  onSaveAccount: (
    email: String,
    provider: EmailProviderPreset,
    host: String,
    port: Int,
    appPassword: String,
    autoSyncEnabled: Boolean,
    syncIntervalHours: Long,
  ) -> Unit,
  onDisconnect: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Default.Email,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
        )
        Text(
          text = if (currentConfig.isConfigured) "Update Synced Email" else "Connect Email for Auto-Sync",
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
        EmailAccountFormBody(
          initialConfig = currentConfig,
          hasExistingPasswordForInitialEmail = hasExistingPasswordForCurrentEmail,
          isTesting = isTesting,
          testResult = testResult,
          onTestConnection = onTestConnection,
          primaryButtonLabel = if (currentConfig.isConfigured) "Update Email & Sync" else "Save Email & Sync",
          onSave = { email, provider, host, port, password, autoSync, interval ->
            onSaveAccount(email, provider, host, port, password, autoSync, interval)
            onDismiss()
          },
        )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EmailAccountFormBody(
  initialConfig: EmailSyncConfig,
  hasExistingPasswordForInitialEmail: Boolean,
  isTesting: Boolean,
  testResult: ImapConnectionTestResult?,
  onTestConnection: (email: String, host: String, port: Int, appPassword: String) -> Unit,
  primaryButtonLabel: String,
  onSave: (
    email: String,
    provider: EmailProviderPreset,
    host: String,
    port: Int,
    appPassword: String,
    autoSyncEnabled: Boolean,
    syncIntervalHours: Long,
  ) -> Unit,
) {
  var email by remember(initialConfig) { mutableStateOf(initialConfig.emailAddress) }
  var provider by remember(initialConfig) { mutableStateOf(initialConfig.provider) }
  var imapHost by remember(initialConfig) {
    mutableStateOf(initialConfig.imapHost.ifBlank { initialConfig.provider.defaultHost })
  }
  var imapPortText by remember(initialConfig) { mutableStateOf(initialConfig.imapPort.toString()) }
  var appPassword by remember(initialConfig) { mutableStateOf("") }
  var showPassword by remember { mutableStateOf(false) }
  var autoSyncEnabled by remember(initialConfig) { mutableStateOf(initialConfig.autoSyncEnabled) }
  var syncIntervalHours by remember(initialConfig) { mutableLongStateOf(initialConfig.syncIntervalHours) }

  val keepingSavedPassword = hasExistingPasswordForInitialEmail &&
    email.trim().equals(initialConfig.emailAddress.trim(), ignoreCase = true)
  val parsedPort = imapPortText.toIntOrNull()?.coerceIn(1, 65535) ?: 993
  val hasValidCredentials = email.contains("@") &&
    imapHost.isNotBlank() &&
    (appPassword.isNotBlank() || keepingSavedPassword)

  Text("Email Provider", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
  FlowRow(
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    EmailProviderPreset.entries.forEach { preset ->
      FilterChip(
        selected = provider == preset,
        onClick = {
          provider = preset
          if (preset.defaultHost.isNotBlank()) {
            imapHost = preset.defaultHost
          }
          imapPortText = preset.defaultPort.toString()
        },
        label = { Text(preset.displayName) },
      )
    }
  }

  OutlinedTextField(
    value = email,
    onValueChange = { updated ->
      email = updated
      val inferred = EmailProviderPreset.inferFromEmail(updated)
      if (updated.contains("@") && inferred != EmailProviderPreset.CUSTOM) {
        provider = inferred
        imapHost = inferred.defaultHost
        imapPortText = inferred.defaultPort.toString()
      }
    },
    label = { Text("Email Address to Sync *") },
    placeholder = { Text("e.g., parent@gmail.com") },
    singleLine = true,
    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
    modifier = Modifier.fillMaxWidth(),
  )

  OutlinedTextField(
    value = appPassword,
    onValueChange = { appPassword = it },
    label = { Text(if (keepingSavedPassword) "App Password (leave blank to keep saved)" else "App Password *") },
    placeholder = { Text("xxxx xxxx xxxx xxxx") },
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
    text = provider.setupHint,
    style = MaterialTheme.typography.labelSmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )

  if (provider == EmailProviderPreset.CUSTOM) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      OutlinedTextField(
        value = imapHost,
        onValueChange = { imapHost = it },
        label = { Text("IMAP Server Host *") },
        placeholder = { Text("imap.example.com") },
        singleLine = true,
        modifier = Modifier.weight(1.8f),
      )
      OutlinedTextField(
        value = imapPortText,
        onValueChange = { imapPortText = it.filter(Char::isDigit).take(5) },
        label = { Text("SSL Port") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.weight(1f),
      )
    }
  } else {
    Text(
      text = "Server: $imapHost:$parsedPort (TLS/SSL)",
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.primary,
    )
  }

  Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
      Text(
        text = "Auto-sync in background",
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
      )
      Text(
        text = "Automatically checks for new school emails and parses them on-device.",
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
      SYNC_INTERVAL_OPTIONS.forEach { (hours, label) ->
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

  Spacer(modifier = Modifier.height(2.dp))
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    OutlinedButton(
      onClick = { onTestConnection(email, imapHost, parsedPort, appPassword) },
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
        onSave(
          email.trim(),
          provider,
          imapHost.trim().ifBlank { provider.defaultHost },
          parsedPort,
          appPassword.trim(),
          autoSyncEnabled,
          syncIntervalHours,
        )
      },
      enabled = hasValidCredentials && !isTesting,
      modifier = Modifier.weight(1.3f),
    ) {
      Text(primaryButtonLabel)
    }
  }
}
