package com.kidplan.app.data

import android.content.Context
import com.kidplan.app.ai.OnDeviceAiEngine
import com.kidplan.app.email.AndroidKeystoreEmailCredentialStore
import com.kidplan.app.email.EmailCredentialStore
import com.kidplan.app.email.ImapConnectionTestResult
import com.kidplan.app.email.ImapEmailSyncWorker
import com.kidplan.app.email.ImapSchoolClient
import com.kidplan.app.gmail.RawGmailMessage
import com.kidplan.app.gmail.SchoolEmailParser
import com.kidplan.app.model.ClassCategory
import com.kidplan.app.model.EmailProviderPreset
import com.kidplan.app.model.ItemPriority
import com.kidplan.app.model.KidPlanDatabaseState
import com.kidplan.app.model.KidProfile
import com.kidplan.app.model.ScheduleItem
import com.kidplan.app.model.ScheduleItemType
import com.kidplan.app.model.WeeklyClass
import com.kidplan.app.notifications.ClassReminderScheduler
import com.kidplan.app.parentvue.AndroidKeystoreParentVueCredentialStore
import com.kidplan.app.parentvue.ParentVueClient
import com.kidplan.app.parentvue.ParentVueConnectionTestResult
import com.kidplan.app.parentvue.ParentVueCredentialStore
import com.kidplan.app.parentvue.ParentVueSyncWorker
import com.kidplan.app.parentvue.ParentVueXmlParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

data class SyncSummaryResult(
  val emailsChecked: Int,
  val newItemsAdded: Int,
  val newClassesAdded: Int,
  val statusMessage: String,
  val parserSource: String = "On-Device AI",
)

class KidPlanRepository(
  private val storageFile: File?,
  private val onDeviceAiEngine: OnDeviceAiEngine? = null,
  private val credentialStore: EmailCredentialStore? = null,
  private val imapClient: ImapSchoolClient = ImapSchoolClient(),
  private val parentVueCredentialStore: ParentVueCredentialStore? = null,
  private val parentVueClient: ParentVueClient = ParentVueClient(),
  initialState: KidPlanDatabaseState = DefaultAppData.createEmptyInitialState(),
  private val onStatePersisted: ((KidPlanDatabaseState) -> Unit)? = null,
) {
  private val json = Json {
    prettyPrint = true
    ignoreUnknownKeys = true
    encodeDefaults = true
  }

  private val mutex = Mutex()
  private val _state = MutableStateFlow(loadInitialState(initialState))
  val state: StateFlow<KidPlanDatabaseState> = _state.asStateFlow()

  private fun loadInitialState(fallback: KidPlanDatabaseState): KidPlanDatabaseState {
    val file = storageFile ?: return fallback
    if (!file.exists()) return fallback
    return runCatching {
      val text = file.readText()
      json.decodeFromString<KidPlanDatabaseState>(text)
    }.getOrElse { fallback }
  }

  private suspend fun persistState(newState: KidPlanDatabaseState) {
    val file = storageFile ?: return
    withContext(Dispatchers.IO) {
      runCatching {
        file.parentFile?.mkdirs()
        val tempFile = File(file.parentFile, "${file.name}.tmp")
        tempFile.writeText(json.encodeToString(KidPlanDatabaseState.serializer(), newState))
        tempFile.renameTo(file)
      }
    }
  }

  private suspend fun updateAndPersist(transform: (KidPlanDatabaseState) -> KidPlanDatabaseState) {
    val updated = mutex.withLock {
      val next = transform(_state.value)
      _state.value = next
      next
    }
    persistState(updated)
    onStatePersisted?.invoke(updated)
  }

  suspend fun addKid(
    name: String,
    grade: String,
    school: String,
    homeroomTeacher: String,
    teacherEmail: String,
    avatarEmoji: String,
    accentColorHex: Long,
  ) {
    val cleanName = name.trim()
    if (cleanName.isBlank()) return
    val cleanTeacherEmail = teacherEmail.trim()
    val newKid = KidProfile(
      id = "kid_${UUID.randomUUID().toString().take(8)}",
      name = cleanName,
      grade = grade.trim(),
      school = school.trim(),
      homeroomTeacher = homeroomTeacher.trim(),
      teacherEmail = cleanTeacherEmail,
      avatarEmoji = avatarEmoji.ifBlank { "🎒" },
      accentColorHex = accentColorHex,
    )
    updateAndPersist { current ->
      val updatedSenders = if (
        cleanTeacherEmail.contains("@") &&
        current.aiConfig.trackedSenders.none { it.equals(cleanTeacherEmail, ignoreCase = true) }
      ) {
        current.aiConfig.trackedSenders + cleanTeacherEmail
      } else {
        current.aiConfig.trackedSenders
      }
      current.copy(
        kids = current.kids + newKid,
        aiConfig = current.aiConfig.copy(trackedSenders = updatedSenders),
      )
    }
  }

  suspend fun updateKid(
    kidId: String,
    name: String,
    grade: String,
    school: String,
    homeroomTeacher: String,
    teacherEmail: String,
    avatarEmoji: String,
    accentColorHex: Long,
  ) {
    val cleanName = name.trim()
    if (cleanName.isBlank()) return
    val cleanTeacherEmail = teacherEmail.trim()
    updateAndPersist { current ->
      val updatedSenders = if (
        cleanTeacherEmail.contains("@") &&
        current.aiConfig.trackedSenders.none { it.equals(cleanTeacherEmail, ignoreCase = true) }
      ) {
        current.aiConfig.trackedSenders + cleanTeacherEmail
      } else {
        current.aiConfig.trackedSenders
      }
      current.copy(
        kids = current.kids.map { existing ->
          if (existing.id == kidId) {
            existing.copy(
              name = cleanName,
              grade = grade.trim(),
              school = school.trim(),
              homeroomTeacher = homeroomTeacher.trim(),
              teacherEmail = cleanTeacherEmail,
              avatarEmoji = avatarEmoji.ifBlank { existing.avatarEmoji },
              accentColorHex = accentColorHex,
            )
          } else {
            existing
          }
        },
        aiConfig = current.aiConfig.copy(trackedSenders = updatedSenders),
      )
    }
  }

  suspend fun deleteKid(kidId: String) {
    updateAndPersist { current ->
      current.copy(
        kids = current.kids.filterNot { it.id == kidId },
        weeklyClasses = current.weeklyClasses.filterNot { it.kidId == kidId },
        scheduleItems = current.scheduleItems.filterNot { it.kidId == kidId },
      )
    }
  }

  suspend fun loadSampleDemoData(referenceDate: LocalDate = LocalDate.now()) {
    val sample = DefaultAppData.createSampleState(referenceDate)
    updateAndPersist { current ->
      current.copy(
        kids = sample.kids,
        weeklyClasses = sample.weeklyClasses,
        scheduleItems = sample.scheduleItems,
        syncedEmails = sample.syncedEmails,
      )
    }
  }

  suspend fun toggleItemCompleted(itemId: String) {
    updateAndPersist { current ->
      val target = current.scheduleItems.firstOrNull { it.id == itemId } ?: return@updateAndPersist current
      val nowCompleted = !target.isCompleted
      val deltaStars = if (nowCompleted) 1 else -1

      current.copy(
        scheduleItems = current.scheduleItems.map { item ->
          if (item.id == itemId) item.copy(isCompleted = nowCompleted) else item
        },
        kids = current.kids.map { kid ->
          if (kid.id == target.kidId) {
            kid.copy(starsEarned = (kid.starsEarned + deltaStars).coerceAtLeast(0))
          } else {
            kid
          }
        },
      )
    }
  }

  suspend fun addCustomScheduleItem(
    kidId: String,
    title: String,
    description: String,
    itemType: ScheduleItemType,
    dateIso: String,
    startTime: String?,
    endTime: String?,
    subject: String,
    priority: ItemPriority,
  ) {
    val newItem = ScheduleItem(
      id = "custom_${UUID.randomUUID()}",
      kidId = kidId,
      title = title.trim(),
      description = description.trim(),
      itemType = itemType,
      dateIso = dateIso,
      startTime = startTime?.takeIf { it.isNotBlank() },
      endTime = endTime?.takeIf { it.isNotBlank() },
      subject = subject.trim().ifBlank { itemType.label },
      priority = priority,
    )
    updateAndPersist { current ->
      current.copy(scheduleItems = current.scheduleItems + newItem)
    }
  }

  suspend fun updateScheduleItem(
    itemId: String,
    kidId: String,
    title: String,
    description: String,
    itemType: ScheduleItemType,
    dateIso: String,
    startTime: String?,
    endTime: String?,
    subject: String,
    priority: ItemPriority,
  ) {
    updateAndPersist { current ->
      current.copy(
        scheduleItems = current.scheduleItems.map { existing ->
          if (existing.id == itemId) {
            existing.copy(
              kidId = kidId,
              title = title.trim(),
              description = description.trim(),
              itemType = itemType,
              dateIso = dateIso.trim(),
              startTime = startTime?.trim()?.takeIf { it.isNotBlank() },
              endTime = endTime?.trim()?.takeIf { it.isNotBlank() },
              subject = subject.trim().ifBlank { itemType.label },
              priority = priority,
            )
          } else {
            existing
          }
        },
      )
    }
  }

  suspend fun deleteScheduleItem(itemId: String) {
    updateAndPersist { current ->
      current.copy(scheduleItems = current.scheduleItems.filterNot { it.id == itemId })
    }
  }

  suspend fun addWeeklyClass(
    kidId: String,
    title: String,
    subject: String,
    teacherOrLocation: String,
    dayOfWeek: Int,
    startTime: String,
    endTime: String,
    category: ClassCategory,
    notes: String,
  ) {
    val newClass = WeeklyClass(
      id = "cls_${UUID.randomUUID()}",
      kidId = kidId,
      title = title.trim(),
      subject = subject.trim().ifBlank { category.label },
      teacherOrLocation = teacherOrLocation.trim(),
      dayOfWeek = dayOfWeek.coerceIn(1, 7),
      startTime = startTime.trim(),
      endTime = endTime.trim(),
      category = category,
      notes = notes.trim(),
    )
    updateAndPersist { current ->
      current.copy(weeklyClasses = current.weeklyClasses + newClass)
    }
  }

  suspend fun updateWeeklyClass(
    classId: String,
    kidId: String,
    title: String,
    subject: String,
    teacherOrLocation: String,
    dayOfWeek: Int,
    startTime: String,
    endTime: String,
    category: ClassCategory,
    notes: String,
  ) {
    updateAndPersist { current ->
      current.copy(
        weeklyClasses = current.weeklyClasses.map { existing ->
          if (existing.id == classId) {
            existing.copy(
              kidId = kidId,
              title = title.trim(),
              subject = subject.trim().ifBlank { category.label },
              teacherOrLocation = teacherOrLocation.trim(),
              dayOfWeek = dayOfWeek.coerceIn(1, 7),
              startTime = startTime.trim(),
              endTime = endTime.trim(),
              category = category,
              notes = notes.trim(),
            )
          } else {
            existing
          }
        },
      )
    }
  }

  suspend fun deleteWeeklyClass(classId: String) {
    updateAndPersist { current ->
      current.copy(weeklyClasses = current.weeklyClasses.filterNot { it.id == classId })
    }
  }

  suspend fun addSenderFilter(filter: String) {
    val clean = filter.trim()
    if (clean.isBlank()) return
    updateAndPersist { current ->
      if (current.aiConfig.trackedSenders.any { it.equals(clean, ignoreCase = true) }) {
        current
      } else {
        current.copy(
          aiConfig = current.aiConfig.copy(
            trackedSenders = current.aiConfig.trackedSenders + clean,
          ),
        )
      }
    }
  }

  suspend fun removeSenderFilter(filter: String) {
    updateAndPersist { current ->
      current.copy(
        aiConfig = current.aiConfig.copy(
          trackedSenders = current.aiConfig.trackedSenders.filterNot { it == filter },
        ),
      )
    }
  }

  suspend fun setPreferGeminiNano(enabled: Boolean) {
    updateAndPersist { current ->
      current.copy(
        aiConfig = current.aiConfig.copy(preferGeminiNano = enabled),
      )
    }
  }

  suspend fun setClassRemindersEnabled(enabled: Boolean) {
    updateAndPersist { current ->
      current.copy(
        notificationSettings = current.notificationSettings.copy(
          classRemindersEnabled = enabled,
          leadTimeMinutes = 60,
        ),
      )
    }
  }

  suspend fun setSkipSchoolOnLcpsHolidays(enabled: Boolean) {
    updateAndPersist { current ->
      current.copy(
        notificationSettings = current.notificationSettings.copy(
          skipSchoolClassesOnLcpsHolidays = enabled,
        ),
      )
    }
  }

  fun hasSavedEmailPassword(email: String): Boolean {
    if (email.isBlank()) return false
    return credentialStore?.hasPassword(email) == true
  }

  suspend fun testEmailConnection(
    email: String,
    host: String,
    port: Int,
    appPassword: String,
  ): ImapConnectionTestResult {
    val effectivePassword = appPassword.trim().ifBlank {
      credentialStore?.getPassword(email).orEmpty()
    }
    if (email.isBlank() || host.isBlank() || effectivePassword.isBlank()) {
      return ImapConnectionTestResult(
        success = false,
        message = "Enter your email address, IMAP server, and App Password to test the connection.",
      )
    }
    return imapClient.testConnection(
      host = host.trim(),
      port = port,
      email = email.trim(),
      password = effectivePassword,
    )
  }

  suspend fun saveEmailAccountConfig(
    emailAddress: String,
    provider: EmailProviderPreset,
    imapHost: String,
    imapPort: Int,
    appPassword: String,
    autoSyncEnabled: Boolean,
    syncIntervalHours: Long,
  ) {
    val cleanEmail = emailAddress.trim()
    val cleanHost = imapHost.trim().ifBlank { provider.defaultHost }
    val cleanPort = imapPort.coerceIn(1, 65535)
    val cleanInterval = syncIntervalHours.coerceIn(1L, 24L)

    if (appPassword.isNotBlank()) {
      credentialStore?.savePassword(cleanEmail, appPassword)
    }

    updateAndPersist { current ->
      current.copy(
        emailSyncConfig = current.emailSyncConfig.copy(
          emailAddress = cleanEmail,
          provider = provider,
          imapHost = cleanHost,
          imapPort = cleanPort,
          autoSyncEnabled = autoSyncEnabled,
          syncIntervalHours = cleanInterval,
          hasCompletedInitialSetup = true,
          lastSyncStatus = if (autoSyncEnabled) {
            "Configured $cleanEmail (${provider.displayName}) • Auto-sync every $cleanInterval hr(s)"
          } else {
            "Configured $cleanEmail (${provider.displayName}) • Manual sync only"
          },
        ),
      )
    }
  }

  suspend fun skipInitialEmailSetup() {
    updateAndPersist { current ->
      current.copy(
        emailSyncConfig = current.emailSyncConfig.copy(
          hasCompletedInitialSetup = true,
          autoSyncEnabled = false,
          lastSyncStatus = "Skipped initial email setup — connect an email anytime in Settings.",
        ),
      )
    }
  }

  suspend fun disconnectEmailAccount() {
    credentialStore?.clearPassword()
    updateAndPersist { current ->
      current.copy(
        emailSyncConfig = current.emailSyncConfig.copy(
          emailAddress = "",
          autoSyncEnabled = false,
          hasCompletedInitialSetup = true,
          lastSyncEpochMs = 0L,
          lastSyncStatus = "Email disconnected. Connect any email account to resume auto-sync.",
        ),
      )
    }
  }

  suspend fun setEmailAutoSyncEnabled(enabled: Boolean) {
    updateAndPersist { current ->
      val email = current.emailSyncConfig.emailAddress
      val interval = current.emailSyncConfig.syncIntervalHours
      current.copy(
        emailSyncConfig = current.emailSyncConfig.copy(
          autoSyncEnabled = enabled,
          lastSyncStatus = when {
            email.isBlank() -> "Select an email account first to enable auto-sync."
            enabled -> "Auto-sync ON for $email (every $interval hr(s))."
            else -> "Auto-sync paused for $email."
          },
        ),
      )
    }
  }

  suspend fun setEmailSyncIntervalHours(hours: Long) {
    val cleanHours = hours.coerceIn(1L, 24L)
    updateAndPersist { current ->
      current.copy(
        emailSyncConfig = current.emailSyncConfig.copy(
          syncIntervalHours = cleanHours,
        ),
      )
    }
  }

  /**
   * Fetches matching school emails directly from the user's configured IMAP inbox
   * and parses them 100% locally via On-Device AI.
   */
  suspend fun syncConfiguredEmailNow(): SyncSummaryResult {
    val snapshot = _state.value
    val cfg = snapshot.emailSyncConfig
    if (!cfg.isConfigured) {
      return SyncSummaryResult(
        emailsChecked = 0,
        newItemsAdded = 0,
        newClassesAdded = 0,
        statusMessage = "No email account configured yet. Choose an email in Settings.",
      )
    }
    val password = credentialStore?.getPassword(cfg.emailAddress)
    if (password.isNullOrBlank()) {
      val msg = "Missing App Password for ${cfg.emailAddress}. Tap Change Email in Settings to re-enter it."
      updateAndPersist { current ->
        current.copy(emailSyncConfig = current.emailSyncConfig.copy(lastSyncStatus = msg))
      }
      return SyncSummaryResult(0, 0, 0, msg)
    }

    val batch = imapClient.fetchRecentSchoolEmails(
      host = cfg.imapHost,
      port = cfg.imapPort,
      email = cfg.emailAddress,
      password = password,
      senderFilters = snapshot.aiConfig.trackedSenders,
      kidNames = snapshot.kids.map { it.name },
    )

    val summary = if (batch.messages.isEmpty()) {
      SyncSummaryResult(
        emailsChecked = 0,
        newItemsAdded = 0,
        newClassesAdded = 0,
        statusMessage = "Checked ${batch.candidateCount} email(s) in ${batch.folderSearched} — no matching school emails found. Add your school domain/teacher email in Settings → Monitored School Senders.",
      )
    } else {
      ingestRawEmails(messages = batch.messages)
    }

    val now = System.currentTimeMillis()
    updateAndPersist { current ->
      current.copy(
        emailSyncConfig = current.emailSyncConfig.copy(
          lastSyncEpochMs = now,
          lastSyncStatus = "Synced ${cfg.emailAddress} (${batch.messages.size} matched of ${batch.candidateCount}): ${summary.statusMessage}",
        ),
      )
    }
    return summary
  }

  // --- LCPS ParentVUE Integration ---

  fun hasSavedParentVuePassword(username: String): Boolean {
    if (username.isBlank()) return false
    return parentVueCredentialStore?.hasPassword(username) == true
  }

  suspend fun testParentVueConnection(
    portalUrl: String,
    username: String,
    password: String,
  ): ParentVueConnectionTestResult {
    val cleanUser = username.trim()
    val effectivePassword = password.trim().ifBlank {
      parentVueCredentialStore?.getPassword(cleanUser).orEmpty()
    }
    if (portalUrl.isBlank() || cleanUser.isBlank() || effectivePassword.isBlank()) {
      return ParentVueConnectionTestResult(
        success = false,
        message = "Enter your LCPS ParentVUE portal URL, username, and password to test login.",
      )
    }
    return parentVueClient.testConnection(
      portalUrl = portalUrl.trim(),
      username = cleanUser,
      password = effectivePassword,
    )
  }

  suspend fun saveParentVueConfig(
    portalUrl: String,
    username: String,
    password: String,
    autoSyncEnabled: Boolean,
    syncIntervalHours: Long,
    syncClasses: Boolean,
    syncAssignments: Boolean,
    syncCalendar: Boolean,
    syncMessages: Boolean,
  ) {
    val cleanPortal = portalUrl.trim().ifBlank { com.kidplan.app.model.ParentVueSyncConfig.DEFAULT_LCPS_PORTAL_URL }
    val cleanUser = username.trim()
    val cleanInterval = syncIntervalHours.coerceIn(1L, 24L)

    if (password.isNotBlank()) {
      parentVueCredentialStore?.savePassword(cleanUser, password)
    }

    updateAndPersist { current ->
      current.copy(
        parentVueConfig = current.parentVueConfig.copy(
          portalUrl = cleanPortal,
          username = cleanUser,
          autoSyncEnabled = autoSyncEnabled,
          syncIntervalHours = cleanInterval,
          syncClasses = syncClasses,
          syncAssignments = syncAssignments,
          syncCalendar = syncCalendar,
          syncMessages = syncMessages,
          lastSyncStatus = if (autoSyncEnabled) {
            "Connected $cleanUser to LCPS ParentVUE • Auto-sync every $cleanInterval hr(s)"
          } else {
            "Connected $cleanUser to LCPS ParentVUE • Manual sync only"
          },
        ),
      )
    }
  }

  suspend fun disconnectParentVue() {
    parentVueCredentialStore?.clearPassword()
    updateAndPersist { current ->
      current.copy(
        parentVueConfig = current.parentVueConfig.copy(
          username = "",
          autoSyncEnabled = false,
          lastSyncEpochMs = 0L,
          linkedChildrenSummary = emptyList(),
          lastSyncStatus = "LCPS ParentVUE disconnected. Reconnect anytime in Settings.",
        ),
      )
    }
  }

  suspend fun setParentVueAutoSyncEnabled(enabled: Boolean) {
    updateAndPersist { current ->
      val cfg = current.parentVueConfig
      current.copy(
        parentVueConfig = cfg.copy(
          autoSyncEnabled = enabled,
          lastSyncStatus = when {
            !cfg.isConfigured -> "Connect LCPS ParentVUE first to enable auto-sync."
            enabled -> "ParentVUE auto-sync ON for ${cfg.username} (every ${cfg.syncIntervalHours} hr(s))."
            else -> "ParentVUE auto-sync paused for ${cfg.username}."
          },
        ),
      )
    }
  }

  suspend fun setParentVueSyncIntervalHours(hours: Long) {
    val cleanHours = hours.coerceIn(1L, 24L)
    updateAndPersist { current ->
      current.copy(
        parentVueConfig = current.parentVueConfig.copy(syncIntervalHours = cleanHours),
      )
    }
  }

  suspend fun setParentVueModules(
    syncClasses: Boolean,
    syncAssignments: Boolean,
    syncCalendar: Boolean,
    syncMessages: Boolean,
  ) {
    updateAndPersist { current ->
      current.copy(
        parentVueConfig = current.parentVueConfig.copy(
          syncClasses = syncClasses,
          syncAssignments = syncAssignments,
          syncCalendar = syncCalendar,
          syncMessages = syncMessages,
        ),
      )
    }
  }

  /**
   * Syncs student profiles, class schedules, gradebook assignments, school calendar events,
   * and teacher messages directly from LCPS ParentVUE.
   */
  suspend fun syncParentVueNow(referenceDate: LocalDate = LocalDate.now()): SyncSummaryResult {
    val snapshot = _state.value
    val cfg = snapshot.parentVueConfig
    if (!cfg.isConfigured) {
      return SyncSummaryResult(
        emailsChecked = 0,
        newItemsAdded = 0,
        newClassesAdded = 0,
        statusMessage = "Connect LCPS ParentVUE in Settings first.",
        parserSource = "LCPS ParentVUE",
      )
    }

    val password = parentVueCredentialStore?.getPassword(cfg.username)
    if (password.isNullOrBlank()) {
      val msg = "Missing ParentVUE password for ${cfg.username}. Tap Update ParentVUE in Settings to re-enter it."
      updateAndPersist { current ->
        current.copy(parentVueConfig = current.parentVueConfig.copy(lastSyncStatus = msg))
      }
      return SyncSummaryResult(0, 0, 0, msg, parserSource = "LCPS ParentVUE")
    }

    val payload = parentVueClient.fetchAllParentVueData(
      portalUrl = cfg.portalUrl,
      username = cfg.username,
      password = password,
      config = cfg,
      referenceDate = referenceDate,
    )

    val syncDateLabel = referenceDate.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US))
    val now = System.currentTimeMillis()
    var newItemsAdded = 0
    var updatedItemsCount = 0
    var newClassesAdded = 0
    val allPxpMessages = mutableListOf<RawGmailMessage>()
    val warningNotes = mutableListOf<String>()
    val linkedSummary = mutableListOf<String>()

    val palette = listOf(0xFF2563EB, 0xFF0D9488, 0xFF7C3AED, 0xFFEA580C, 0xFFDB2777)
    val emojis = listOf("🚀", "🦖", "🌟", "🎨", "⚽")

    updateAndPersist { current ->
      val mergedKids = current.kids.toMutableList()
      val mergedClasses = current.weeklyClasses.toMutableList()
      val existingClassKeys = mergedClasses.map {
        "${it.kidId}|${it.dayOfWeek}|${it.startTime}|${it.title.lowercase()}"
      }.toMutableSet()

      val mergedItems = current.scheduleItems.toMutableList()
      val existingItemIndexById = mergedItems.withIndex().associate { it.value.id to it.index }.toMutableMap()
      val existingItemKeys = mergedItems.map { itemDedupKey(it) }.toMutableSet()

      payload.children.forEachIndexed { childIndex, bundle ->
        val child = bundle.child
        warningNotes += bundle.warnings
        allPxpMessages += bundle.messages

        val existingKidIdx = mergedKids.indexOfFirst { kid ->
          kid.parentVueChildIntId == child.childIntId ||
            kid.name.equals(child.firstName, ignoreCase = true) ||
            kid.name.equals(child.fullName, ignoreCase = true) ||
            child.fullName.contains(kid.name, ignoreCase = true)
        }

        val firstTeacher = bundle.classes.firstOrNull { it.teacherName.isNotBlank() }
        val kidId = if (existingKidIdx >= 0) {
          val existing = mergedKids[existingKidIdx]
          mergedKids[existingKidIdx] = existing.copy(
            grade = child.grade.ifBlank { existing.grade },
            school = child.schoolName.ifBlank { existing.school },
            homeroomTeacher = existing.homeroomTeacher.ifBlank { firstTeacher?.teacherName.orEmpty() },
            teacherEmail = existing.teacherEmail.ifBlank { firstTeacher?.teacherEmail.orEmpty() },
            parentVueChildIntId = child.childIntId,
          )
          existing.id
        } else {
          val newKidId = "kid_pv_${child.childIntId}_${UUID.randomUUID().toString().take(6)}"
          mergedKids += KidProfile(
            id = newKidId,
            name = child.firstName.ifBlank { child.fullName },
            grade = child.grade,
            school = child.schoolName,
            homeroomTeacher = firstTeacher?.teacherName.orEmpty(),
            teacherEmail = firstTeacher?.teacherEmail.orEmpty(),
            avatarEmoji = emojis[(mergedKids.size + childIndex) % emojis.size],
            accentColorHex = palette[(mergedKids.size + childIndex) % palette.size],
            parentVueChildIntId = child.childIntId,
          )
          newKidId
        }

        linkedSummary += buildString {
          append(child.firstName.ifBlank { child.fullName })
          if (child.grade.isNotBlank()) append(" (${child.grade})")
          if (child.schoolName.isNotBlank()) append(" • ${child.schoolName}")
        }

        // Merge weekly classes
        val parsedClasses = ParentVueXmlParser.toWeeklyClasses(
          kidId = kidId,
          courses = bundle.classes,
          schoolName = child.schoolName,
        )
        for (cls in parsedClasses) {
          val key = "${cls.kidId}|${cls.dayOfWeek}|${cls.startTime}|${cls.title.lowercase()}"
          if (existingClassKeys.add(key)) {
            mergedClasses += cls
            newClassesAdded++
          }
        }

        // Merge gradebook assignments + calendar events
        val incomingItems = ParentVueXmlParser.toScheduleItemsFromAssignments(
          kidId = kidId,
          assignments = bundle.assignments,
          syncDateLabel = syncDateLabel,
        ) + ParentVueXmlParser.toScheduleItemsFromCalendar(
          kidId = kidId,
          events = bundle.calendarEvents,
          syncDateLabel = syncDateLabel,
        )

        for (item in incomingItems) {
          val existingIdx = existingItemIndexById[item.id]
          if (existingIdx != null) {
            val prev = mergedItems[existingIdx]
            if (prev.description != item.description || prev.isCompleted != item.isCompleted || prev.dateIso != item.dateIso) {
              mergedItems[existingIdx] = prev.copy(
                description = item.description,
                dateIso = item.dateIso,
                priority = item.priority,
                isCompleted = prev.isCompleted || item.isCompleted,
              )
              updatedItemsCount++
            }
          } else {
            val key = itemDedupKey(item)
            if (existingItemKeys.add(key)) {
              existingItemIndexById[item.id] = mergedItems.size
              mergedItems += item
              newItemsAdded++
            }
          }
        }
      }

      val statusNote = buildString {
        append("Synced ${payload.children.size} student(s): +$newItemsAdded item(s), +$newClassesAdded class(es)")
        if (updatedItemsCount > 0) append(", $updatedItemsCount updated")
        if (allPxpMessages.isNotEmpty()) append(", ${allPxpMessages.size} msg(s)")
        if (warningNotes.isNotEmpty()) append(" (${warningNotes.first()})")
      }

      current.copy(
        kids = mergedKids,
        weeklyClasses = mergedClasses,
        scheduleItems = mergedItems,
        parentVueConfig = current.parentVueConfig.copy(
          lastSyncEpochMs = now,
          lastSyncStatus = statusNote,
          linkedChildrenSummary = linkedSummary,
        ),
      )
    }

    // Feed ParentVUE inbox messages into On-Device AI / Smart Parser
    var msgItemsAdded = 0
    if (allPxpMessages.isNotEmpty()) {
      val msgSummary = ingestRawEmails(messages = allPxpMessages, referenceDate = referenceDate)
      msgItemsAdded = msgSummary.newItemsAdded
      newItemsAdded += msgItemsAdded
    }

    val finalMsg = buildString {
      append("LCPS ParentVUE synced ${payload.children.size} student(s): ")
      append("+$newItemsAdded task/event(s), +$newClassesAdded class(es)")
      if (msgItemsAdded > 0) append(" (incl. $msgItemsAdded from teacher messages)")
      append(".")
    }

    updateAndPersist { current ->
      current.copy(
        parentVueConfig = current.parentVueConfig.copy(
          lastSyncEpochMs = System.currentTimeMillis(),
          lastSyncStatus = finalMsg,
        ),
      )
    }

    return SyncSummaryResult(
      emailsChecked = allPxpMessages.size,
      newItemsAdded = newItemsAdded,
      newClassesAdded = newClassesAdded,
      statusMessage = finalMsg,
      parserSource = "LCPS ParentVUE",
    )
  }

  /**
   * Parses and imports one or more school emails/notes 100% on-device using Gemini Nano
   * (via ML Kit GenAI Prompt API / AICore) when available, with automatic offline fallback.
   */
  suspend fun ingestRawEmails(
    messages: List<RawGmailMessage>,
    referenceDate: LocalDate = LocalDate.now(),
  ): SyncSummaryResult {
    val now = System.currentTimeMillis()
    val snapshot = _state.value
    val preferNano = snapshot.aiConfig.preferGeminiNano

    // Never drop extracted tasks if the user hasn't added a student profile yet:
    // use a fallback "Student" profile and persist it automatically if items/classes are extracted.
    val fallbackKid = KidProfile(
      id = "kid_default",
      name = "Student",
      grade = "",
      school = "",
      homeroomTeacher = "",
      teacherEmail = "",
      avatarEmoji = "🎒",
      accentColorHex = 0xFF2563EB,
    )
    val effectiveKids = snapshot.kids.ifEmpty { listOf(fallbackKid) }

    val parsedResults = messages.map { msg ->
      if (onDeviceAiEngine != null) {
        onDeviceAiEngine.parseSchoolMessage(
          message = msg,
          kids = effectiveKids,
          referenceDate = referenceDate,
          preferGeminiNano = preferNano,
          nowEpochMs = now,
        )
      } else {
        SchoolEmailParser.parseEmail(
          message = msg,
          kids = effectiveKids,
          nowEpochMs = now,
          fallbackDate = referenceDate,
        ).let { parsed ->
          parsed.copy(emailRecord = parsed.emailRecord.copy(parserSource = "On-Device Smart Parser"))
        }
      }
    }

    val usedSource = parsedResults.firstOrNull()?.emailRecord?.parserSource ?: "On-Device AI"
    var newItemsAdded = 0
    var newClassesAdded = 0

    updateAndPersist { current ->
      val existingItemIds = current.scheduleItems.map { it.id }.toMutableSet()
      val existingItemKeys = current.scheduleItems.map { itemDedupKey(it) }.toMutableSet()
      val mergedItems = current.scheduleItems.toMutableList()
      for (parsed in parsedResults) {
        for (item in parsed.items) {
          val key = itemDedupKey(item)
          if (item.id !in existingItemIds && existingItemKeys.add(key)) {
            existingItemIds.add(item.id)
            mergedItems += item
            newItemsAdded++
          }
        }
      }

      val existingClassKeys = current.weeklyClasses.map {
        "${it.kidId}|${it.dayOfWeek}|${it.startTime}|${it.title.lowercase()}"
      }.toMutableSet()
      val mergedClasses = current.weeklyClasses.toMutableList()
      for (parsed in parsedResults) {
        for (cls in parsed.classes) {
          val key = "${cls.kidId}|${cls.dayOfWeek}|${cls.startTime}|${cls.title.lowercase()}"
          if (existingClassKeys.add(key)) {
            mergedClasses += cls
            newClassesAdded++
          }
        }
      }

      val needsFallbackKid = current.kids.isEmpty() && (
        mergedItems.any { it.kidId == fallbackKid.id } ||
          mergedClasses.any { it.kidId == fallbackKid.id }
        )
      val mergedKids = if (needsFallbackKid) listOf(fallbackKid) else current.kids

      val newRecordsById = parsedResults.associate { it.emailRecord.id to it.emailRecord }
      val mergedRecords = (newRecordsById.values + current.syncedEmails.filterNot { it.id in newRecordsById })
        .sortedByDescending { it.syncedAtEpochMs }
        .take(40)

      val status = "$usedSource analyzed ${messages.size} email(s): +$newItemsAdded task/event(s), +$newClassesAdded class(es)"
      current.copy(
        kids = mergedKids,
        weeklyClasses = mergedClasses,
        scheduleItems = mergedItems,
        syncedEmails = mergedRecords,
        aiConfig = current.aiConfig.copy(
          lastProcessedEpochMs = now,
          lastAiStatusNote = status,
        ),
      )
    }

    val message = if (newItemsAdded == 0 && newClassesAdded == 0) {
      "$usedSource checked ${messages.size} email(s) — no new dated tasks or classes found."
    } else {
      "$usedSource checked ${messages.size} email(s) — added $newItemsAdded task/event(s) and $newClassesAdded class(es)."
    }
    return SyncSummaryResult(
      emailsChecked = messages.size,
      newItemsAdded = newItemsAdded,
      newClassesAdded = newClassesAdded,
      statusMessage = message,
      parserSource = usedSource,
    )
  }

  private fun itemDedupKey(item: ScheduleItem): String {
    return "${item.kidId}|${item.dateIso}|${item.title.trim().lowercase()}"
  }

  companion object {
    fun create(context: Context, onDeviceAiEngine: OnDeviceAiEngine): KidPlanRepository {
      val appContext = context.applicationContext
      val file = File(appContext.filesDir, "kidplan_state.json")
      val credentialStore = AndroidKeystoreEmailCredentialStore(appContext)
      val parentVueCredentialStore = AndroidKeystoreParentVueCredentialStore(appContext)
      return KidPlanRepository(
        storageFile = file,
        onDeviceAiEngine = onDeviceAiEngine,
        credentialStore = credentialStore,
        parentVueCredentialStore = parentVueCredentialStore,
        onStatePersisted = { updatedState ->
          ClassReminderScheduler.syncReminders(appContext, updatedState)
          ImapEmailSyncWorker.syncWorkSchedule(appContext, updatedState.emailSyncConfig)
          ParentVueSyncWorker.syncWorkSchedule(appContext, updatedState.parentVueConfig)
        },
      )
    }
  }
}
