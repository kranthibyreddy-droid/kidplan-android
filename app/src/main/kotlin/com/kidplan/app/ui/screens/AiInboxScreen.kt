package com.kidplan.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kidplan.app.ai.OnDeviceAiState
import com.kidplan.app.ai.OnDeviceAiStatus
import com.kidplan.app.model.EmailSyncConfig
import com.kidplan.app.model.KidProfile
import com.kidplan.app.model.ParentVueSyncConfig
import com.kidplan.app.model.SyncedEmailRecord
import com.kidplan.app.ui.KidPlanUiState
import com.kidplan.app.ui.theme.AdaptiveLayoutSpec
import com.kidplan.app.ui.theme.BadgeActionBg
import com.kidplan.app.ui.theme.BadgeActionFg
import com.kidplan.app.ui.theme.BadgeBreakBg
import com.kidplan.app.ui.theme.BadgeBreakFg
import com.kidplan.app.ui.theme.BadgeProjectBg
import com.kidplan.app.ui.theme.BadgeProjectFg

@Composable
fun AiInboxScreen(
  uiState: KidPlanUiState,
  layoutSpec: AdaptiveLayoutSpec,
  onParseSchoolNote: (sender: String, subject: String, body: String) -> Unit,
  onRefreshAiStatus: () -> Unit,
  onDownloadAiModel: () -> Unit,
  onSyncEmailNow: () -> Unit,
  onOpenUpdateEmailDialog: () -> Unit,
  onSyncParentVueNow: () -> Unit,
  onOpenParentVueDialog: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val kidsById = remember(uiState.db.kids) { uiState.db.kids.associateBy { it.id } }
  val horizontalPadding = layoutSpec.horizontalPadding
  val bottomPadding = if (layoutSpec.isCompactWidth) 96.dp else 32.dp

  if (layoutSpec.useTwoPaneGmail) {
    // Expanded tablet 2-pane layout: On-Device AI Engine & Extractor on Left, Parsed History on Right
    Row(
      modifier = modifier
        .fillMaxSize()
        .padding(horizontal = horizontalPadding),
      horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
      LazyColumn(
        modifier = Modifier
          .weight(0.47f)
          .fillMaxHeight(),
        contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        item {
          ConnectedEmailQuickCard(
            config = uiState.db.emailSyncConfig,
            isSyncing = uiState.isSyncingEmail,
            onSyncNow = onSyncEmailNow,
            onUpdateEmail = onOpenUpdateEmailDialog,
          )
        }
        item {
          ParentVueQuickCard(
            config = uiState.db.parentVueConfig,
            isSyncing = uiState.isSyncingParentVue,
            onSyncNow = onSyncParentVueNow,
            onConfigure = onOpenParentVueDialog,
          )
        }
        item {
          OnDeviceAiHeroCard(
            aiState = uiState.onDeviceAiState,
            lastStatusNote = uiState.db.aiConfig.lastAiStatusNote,
            onRefreshStatus = onRefreshAiStatus,
            onDownloadModel = onDownloadAiModel,
          )
        }
        item {
          QuickOnDeviceExtractCard(
            isProcessing = uiState.isProcessingAi,
            isGeminiNanoReady = uiState.onDeviceAiState.isGeminiNanoReady && uiState.db.aiConfig.preferGeminiNano,
            onParseSchoolNote = onParseSchoolNote,
          )
        }
      }

      LazyColumn(
        modifier = Modifier
          .weight(0.53f)
          .fillMaxHeight(),
        contentPadding = PaddingValues(top = 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        item {
          Text(
            text = "Processed School Updates (${uiState.db.syncedEmails.size})",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        items(uiState.db.syncedEmails, key = { it.id }) { record ->
          ParsedUpdateCard(record = record, kidsById = kidsById)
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
          ConnectedEmailQuickCard(
            config = uiState.db.emailSyncConfig,
            isSyncing = uiState.isSyncingEmail,
            onSyncNow = onSyncEmailNow,
            onUpdateEmail = onOpenUpdateEmailDialog,
          )
        }
        item {
          ParentVueQuickCard(
            config = uiState.db.parentVueConfig,
            isSyncing = uiState.isSyncingParentVue,
            onSyncNow = onSyncParentVueNow,
            onConfigure = onOpenParentVueDialog,
          )
        }
        item {
          OnDeviceAiHeroCard(
            aiState = uiState.onDeviceAiState,
            lastStatusNote = uiState.db.aiConfig.lastAiStatusNote,
            onRefreshStatus = onRefreshAiStatus,
            onDownloadModel = onDownloadAiModel,
          )
        }
        item {
          QuickOnDeviceExtractCard(
            isProcessing = uiState.isProcessingAi,
            isGeminiNanoReady = uiState.onDeviceAiState.isGeminiNanoReady && uiState.db.aiConfig.preferGeminiNano,
            onParseSchoolNote = onParseSchoolNote,
          )
        }
        item {
          Text(
            text = "Processed School Updates (${uiState.db.syncedEmails.size})",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        items(uiState.db.syncedEmails, key = { it.id }) { record ->
          ParsedUpdateCard(record = record, kidsById = kidsById)
        }
      }
    }
  }
}

@Composable
private fun ParentVueQuickCard(
  config: ParentVueSyncConfig,
  isSyncing: Boolean,
  onSyncNow: () -> Unit,
  onConfigure: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = if (config.isConfigured) BadgeBreakBg else MaterialTheme.colorScheme.primaryContainer,
        ) {
          Icon(
            imageVector = Icons.Default.School,
            contentDescription = null,
            tint = if (config.isConfigured) BadgeBreakFg else MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(8.dp).size(18.dp),
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "LCPS ParentVUE",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = if (config.isConfigured) {
              "${config.username} • ${if (config.autoSyncEnabled) "Auto every ${config.syncIntervalHours}h" else "Manual"}"
            } else {
              "Connect portal.lcps.org for classes, grades & calendar"
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        if (config.isConfigured) {
          Button(
            onClick = onSyncNow,
            enabled = !isSyncing,
          ) {
            if (isSyncing) {
              CircularProgressIndicator(
                modifier = Modifier.size(14.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.onPrimary,
              )
            } else {
              Icon(
                imageVector = Icons.Default.Sync,
                contentDescription = null,
                modifier = Modifier.size(15.dp),
              )
            }
            Spacer(modifier = Modifier.width(5.dp))
            Text(if (isSyncing) "Syncing" else "Sync")
          }
        } else {
          OutlinedButton(onClick = onConfigure) {
            Text("Connect")
          }
        }
      }
      if (config.isConfigured && config.lastSyncStatus.isNotBlank()) {
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = config.lastSyncStatus,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

@Composable
private fun OnDeviceAiHeroCard(
  aiState: OnDeviceAiState,
  lastStatusNote: String,
  onRefreshStatus: () -> Unit,
  onDownloadModel: () -> Unit,
) {
  val (pillBg, pillFg, pillText) = when (aiState.status) {
    OnDeviceAiStatus.READY -> Triple(BadgeBreakBg, BadgeBreakFg, "Gemini Nano Ready")
    OnDeviceAiStatus.DOWNLOADABLE -> Triple(BadgeActionBg, BadgeActionFg, "Downloadable")
    OnDeviceAiStatus.DOWNLOADING -> Triple(BadgeProjectBg, BadgeProjectFg, "Downloading...")
    OnDeviceAiStatus.CHECKING -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, "Checking...")
    OnDeviceAiStatus.LOCAL_FALLBACK -> Triple(BadgeProjectBg, BadgeProjectFg, "Offline Local AI")
  }

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = MaterialTheme.colorScheme.primaryContainer,
        ) {
          Icon(
            imageVector = Icons.Default.Memory,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(10.dp),
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = "On-Device AI Engine",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
          )
          Text(
            text = "100% Local • Zero Cloud APIs",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary,
            fontWeight = FontWeight.SemiBold,
          )
        }
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = pillBg,
        ) {
          Text(
            text = pillText,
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
      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = lastStatusNote,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Spacer(modifier = Modifier.height(12.dp))
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(10.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Default.Share,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
          Text(
            text = "Tip: Share any school email from Gmail, Schoology, or Messages directly to KidPlan — Gemini Nano parses it locally!",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
          )
        }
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
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Download Gemini Nano")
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
          Text("Check Device AI")
        }
      }
    }
  }
}

@Composable
private fun ConnectedEmailQuickCard(
  config: EmailSyncConfig,
  isSyncing: Boolean,
  onSyncNow: () -> Unit,
  onUpdateEmail: () -> Unit,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = RoundedCornerShape(12.dp),
          color = if (config.isConfigured) BadgeBreakBg else BadgeActionBg,
        ) {
          Icon(
            imageVector = Icons.Default.Email,
            contentDescription = null,
            tint = if (config.isConfigured) BadgeBreakFg else BadgeActionFg,
            modifier = Modifier.padding(10.dp),
          )
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = if (config.isConfigured) config.emailAddress else "No Email Selected",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = if (config.isConfigured) {
              "${config.provider.displayName} • ${if (config.autoSyncEnabled) "Auto-sync every ${config.syncIntervalHours}h" else "Manual sync"}"
            } else {
              "Choose an email account for background IMAP auto-sync"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      Spacer(modifier = Modifier.height(6.dp))
      Text(
        text = config.lastSyncStatus,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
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
          Text(if (config.isConfigured) "Change Email" else "Select Email")
        }
      }
    }
  }
}

@Composable
private fun QuickOnDeviceExtractCard(
  isProcessing: Boolean,
  isGeminiNanoReady: Boolean,
  onParseSchoolNote: (sender: String, subject: String, body: String) -> Unit,
) {
  var sender by remember { mutableStateOf("") }
  var subject by remember { mutableStateOf("") }
  var body by remember { mutableStateOf("") }

  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(18.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Default.AutoAwesome,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Text(
          text = "Extract Tasks from School Email / Note",
          style = MaterialTheme.typography.titleSmall,
          fontWeight = FontWeight.Bold,
        )
      }

      Text(
        text = "Paste any teacher newsletter, homework notice, or parent message. On-device AI extracts due dates, tests, study words, and classes locally.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      OutlinedButton(
        onClick = {
          sender = "teacher@school.edu"
          subject = "Grade 5 Weekly Update"
          body = """
            Hi families! Upcoming dates:
            Wednesday, December 16th: States & Capitals Quiz
            Friday, December 18th: Winter Class Celebration 1:30 - 2:15 PM
          """.trimIndent()
        },
        enabled = !isProcessing,
      ) {
        Text("Fill Sample School Newsletter")
      }

      OutlinedTextField(
        value = sender,
        onValueChange = { sender = it },
        label = { Text("From / Source") },
        placeholder = { Text("e.g., teacher@school.org") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(
        value = subject,
        onValueChange = { subject = it },
        label = { Text("Subject / Title") },
        placeholder = { Text("e.g., Grade 2 Weekly Newsletter") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
      )
      OutlinedTextField(
        value = body,
        onValueChange = { body = it },
        label = { Text("School Email or Note") },
        placeholder = { Text("Paste text here...") },
        minLines = 3,
        modifier = Modifier.fillMaxWidth(),
      )

      Button(
        onClick = {
          onParseSchoolNote(sender, subject, body)
          subject = ""
          body = ""
        },
        enabled = !isProcessing && (subject.isNotBlank() || body.isNotBlank()),
        modifier = Modifier.fillMaxWidth(),
      ) {
        if (isProcessing) {
          CircularProgressIndicator(
            modifier = Modifier.size(16.dp),
            strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.onPrimary,
          )
        } else {
          Icon(
            imageVector = Icons.Default.AutoAwesome,
            contentDescription = null,
            modifier = Modifier.size(18.dp),
          )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          when {
            isProcessing -> "Analyzing On-Device..."
            isGeminiNanoReady -> "Extract with Gemini Nano (On-Device)"
            else -> "Extract with On-Device AI"
          },
        )
      }
    }
  }
}

@Composable
private fun ParsedUpdateCard(
  record: SyncedEmailRecord,
  kidsById: Map<String, KidProfile>,
) {
  Card(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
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
            imageVector = Icons.Default.Email,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = record.sender.substringBefore("<").trim().ifBlank { record.sender },
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
        Text(
          text = record.date,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = record.subject,
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = FontWeight.SemiBold,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = record.summary,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Spacer(modifier = Modifier.height(8.dp))
      Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
        ) {
          Text(
            text = "${record.extractedCount} item(s)",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
        Surface(
          shape = RoundedCornerShape(8.dp),
          color = BadgeProjectBg,
        ) {
          Text(
            text = record.parserSource,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = BadgeProjectFg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
          )
        }
        record.matchedKidIds.mapNotNull { kidsById[it] }.forEach { kid ->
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
      }
    }
  }
}
