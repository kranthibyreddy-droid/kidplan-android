package com.kidplan.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.kidplan.app.ai.DailyAiBriefResult
import com.kidplan.app.ai.OnDeviceAiEngine
import com.kidplan.app.ai.OnDeviceAiState
import com.kidplan.app.data.KidPlanRepository
import com.kidplan.app.data.LcpsCalendar
import com.kidplan.app.email.ImapConnectionTestResult
import com.kidplan.app.gmail.RawGmailMessage
import com.kidplan.app.model.ClassCategory
import com.kidplan.app.model.EmailProviderPreset
import com.kidplan.app.model.ItemPriority
import com.kidplan.app.model.KidPlanDatabaseState
import com.kidplan.app.model.ScheduleItemType
import com.kidplan.app.parentvue.ParentVueConnectionTestResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.util.UUID

enum class KidPlanTab(val label: String) {
  TODAY("Today"),
  TASKS("Tasks"),
  CLASSES("Classes"),
  AI_INBOX("AI Inbox"),
  SETTINGS("Settings"),
}

enum class TaskFilter(val label: String) {
  UPCOMING("Upcoming"),
  DUE_SOON("Due Soon"),
  TESTS_PROJECTS("Tests & Projects"),
  HOMEWORK("Homework"),
  ACTIONS("Parent Actions"),
  PAST("Past"),
  COMPLETED("Done"),
}

data class KidPlanUiState(
  val db: KidPlanDatabaseState = KidPlanDatabaseState(),
  val activeTab: KidPlanTab = KidPlanTab.TODAY,
  val selectedKidId: String? = null,
  val selectedDate: LocalDate = defaultInitialDate(),
  val displayedMonth: YearMonth = YearMonth.from(defaultInitialDate()),
  val isMonthCalendarExpanded: Boolean = true,
  val selectedTaskFilter: TaskFilter = TaskFilter.UPCOMING,
  val selectedClassDayOfWeek: Int = defaultInitialDate().dayOfWeek.value,
  val onDeviceAiState: OnDeviceAiState = OnDeviceAiState(),
  val isProcessingAi: Boolean = false,
  val isSyncingEmail: Boolean = false,
  val isTestingEmail: Boolean = false,
  val emailTestResult: ImapConnectionTestResult? = null,
  val isSyncingParentVue: Boolean = false,
  val isTestingParentVue: Boolean = false,
  val parentVueTestResult: ParentVueConnectionTestResult? = null,
  val isGeneratingBrief: Boolean = false,
  val dailyBrief: DailyAiBriefResult? = null,
  val dailyBriefDate: LocalDate? = null,
  val dailyBriefKidId: String? = null,
  val bannerMessage: String? = null,
) {
  companion object {
    fun defaultInitialDate(): LocalDate = LocalDate.now()
  }
}

private data class UiControlsState(
  val activeTab: KidPlanTab = KidPlanTab.TODAY,
  val selectedKidId: String? = null,
  val selectedDate: LocalDate = KidPlanUiState.defaultInitialDate(),
  val displayedMonth: YearMonth = YearMonth.from(KidPlanUiState.defaultInitialDate()),
  val isMonthCalendarExpanded: Boolean = true,
  val selectedTaskFilter: TaskFilter = TaskFilter.UPCOMING,
  val selectedClassDayOfWeek: Int = KidPlanUiState.defaultInitialDate().dayOfWeek.value,
  val isProcessingAi: Boolean = false,
  val isSyncingEmail: Boolean = false,
  val isTestingEmail: Boolean = false,
  val emailTestResult: ImapConnectionTestResult? = null,
  val isSyncingParentVue: Boolean = false,
  val isTestingParentVue: Boolean = false,
  val parentVueTestResult: ParentVueConnectionTestResult? = null,
  val isGeneratingBrief: Boolean = false,
  val dailyBrief: DailyAiBriefResult? = null,
  val dailyBriefDate: LocalDate? = null,
  val dailyBriefKidId: String? = null,
  val bannerMessage: String? = null,
)

class KidPlanViewModel(
  private val repository: KidPlanRepository,
  private val onDeviceAiEngine: OnDeviceAiEngine? = null,
) : ViewModel() {

  private val controls = MutableStateFlow(UiControlsState())
  private val aiStateFlow = onDeviceAiEngine?.aiState ?: MutableStateFlow(OnDeviceAiState())

  val uiState: StateFlow<KidPlanUiState> = combine(
    repository.state,
    controls,
    aiStateFlow,
  ) { db, ctrl, aiState ->
    KidPlanUiState(
      db = db,
      activeTab = ctrl.activeTab,
      selectedKidId = ctrl.selectedKidId,
      selectedDate = ctrl.selectedDate,
      displayedMonth = ctrl.displayedMonth,
      isMonthCalendarExpanded = ctrl.isMonthCalendarExpanded,
      selectedTaskFilter = ctrl.selectedTaskFilter,
      selectedClassDayOfWeek = ctrl.selectedClassDayOfWeek,
      onDeviceAiState = aiState,
      isProcessingAi = ctrl.isProcessingAi,
      isSyncingEmail = ctrl.isSyncingEmail,
      isTestingEmail = ctrl.isTestingEmail,
      emailTestResult = ctrl.emailTestResult,
      isSyncingParentVue = ctrl.isSyncingParentVue,
      isTestingParentVue = ctrl.isTestingParentVue,
      parentVueTestResult = ctrl.parentVueTestResult,
      isGeneratingBrief = ctrl.isGeneratingBrief,
      dailyBrief = ctrl.dailyBrief,
      dailyBriefDate = ctrl.dailyBriefDate,
      dailyBriefKidId = ctrl.dailyBriefKidId,
      bannerMessage = ctrl.bannerMessage,
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5_000),
    initialValue = KidPlanUiState(db = repository.state.value),
  )

  init {
    refreshOnDeviceAiStatus()
  }

  fun selectTab(tab: KidPlanTab) {
    controls.update { it.copy(activeTab = tab) }
  }

  fun selectKid(kidId: String?) {
    controls.update {
      it.copy(
        selectedKidId = kidId,
        dailyBrief = null,
      )
    }
  }

  fun selectDate(date: LocalDate) {
    controls.update {
      it.copy(
        selectedDate = date,
        displayedMonth = YearMonth.from(date),
        dailyBrief = null,
      )
    }
  }

  fun selectMonth(month: YearMonth) {
    controls.update { it.copy(displayedMonth = month) }
  }

  fun toggleCalendarViewMode() {
    controls.update { it.copy(isMonthCalendarExpanded = !it.isMonthCalendarExpanded) }
  }

  fun jumpToToday() {
    val initial = KidPlanUiState.defaultInitialDate()
    controls.update {
      it.copy(
        selectedDate = initial,
        displayedMonth = YearMonth.from(initial),
        dailyBrief = null,
      )
    }
  }

  fun selectTaskFilter(filter: TaskFilter) {
    controls.update { it.copy(selectedTaskFilter = filter) }
  }

  fun selectClassDay(dayOfWeek: Int) {
    controls.update { it.copy(selectedClassDayOfWeek = dayOfWeek.coerceIn(1, 7)) }
  }

  fun dismissBanner() {
    controls.update { it.copy(bannerMessage = null) }
  }

  fun showMessage(message: String) {
    controls.update { it.copy(bannerMessage = message) }
  }

  fun addKid(
    name: String,
    grade: String,
    school: String,
    homeroomTeacher: String,
    teacherEmail: String,
    avatarEmoji: String,
    accentColorHex: Long,
  ) {
    if (name.isBlank()) return
    viewModelScope.launch {
      repository.addKid(
        name = name,
        grade = grade,
        school = school,
        homeroomTeacher = homeroomTeacher,
        teacherEmail = teacherEmail,
        avatarEmoji = avatarEmoji,
        accentColorHex = accentColorHex,
      )
      controls.update { it.copy(bannerMessage = "Added student \"${name.trim()}\".") }
    }
  }

  fun updateKid(
    kidId: String,
    name: String,
    grade: String,
    school: String,
    homeroomTeacher: String,
    teacherEmail: String,
    avatarEmoji: String,
    accentColorHex: Long,
  ) {
    if (name.isBlank()) return
    viewModelScope.launch {
      repository.updateKid(
        kidId = kidId,
        name = name,
        grade = grade,
        school = school,
        homeroomTeacher = homeroomTeacher,
        teacherEmail = teacherEmail,
        avatarEmoji = avatarEmoji,
        accentColorHex = accentColorHex,
      )
      controls.update { it.copy(bannerMessage = "Updated student \"${name.trim()}\".") }
    }
  }

  fun deleteKid(kidId: String) {
    viewModelScope.launch {
      repository.deleteKid(kidId)
      controls.update { ctrl ->
        ctrl.copy(
          selectedKidId = if (ctrl.selectedKidId == kidId) null else ctrl.selectedKidId,
          bannerMessage = "Removed student profile.",
        )
      }
    }
  }

  fun loadSampleDemoData() {
    viewModelScope.launch {
      repository.loadSampleDemoData()
      controls.update { it.copy(bannerMessage = "Loaded sample schedule data.") }
    }
  }

  fun toggleItemCompleted(itemId: String) {
    viewModelScope.launch {
      repository.toggleItemCompleted(itemId)
    }
  }

  fun updateScheduleItem(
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
    if (title.isBlank()) return
    viewModelScope.launch {
      repository.updateScheduleItem(
        itemId = itemId,
        kidId = kidId,
        title = title,
        description = description,
        itemType = itemType,
        dateIso = dateIso,
        startTime = startTime,
        endTime = endTime,
        subject = subject,
        priority = priority,
      )
      controls.update { it.copy(bannerMessage = "Updated \"${title.trim()}\".") }
    }
  }

  fun deleteScheduleItem(itemId: String) {
    viewModelScope.launch {
      repository.deleteScheduleItem(itemId)
    }
  }

  fun addCustomItem(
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
    if (title.isBlank()) return
    viewModelScope.launch {
      repository.addCustomScheduleItem(
        kidId = kidId,
        title = title,
        description = description,
        itemType = itemType,
        dateIso = dateIso,
        startTime = startTime,
        endTime = endTime,
        subject = subject,
        priority = priority,
      )
      controls.update { it.copy(bannerMessage = "Added \"$title\" to schedule.") }
    }
  }

  fun addWeeklyClass(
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
    if (title.isBlank()) return
    viewModelScope.launch {
      repository.addWeeklyClass(
        kidId = kidId,
        title = title,
        subject = subject,
        teacherOrLocation = teacherOrLocation,
        dayOfWeek = dayOfWeek,
        startTime = startTime,
        endTime = endTime,
        category = category,
        notes = notes,
      )
      controls.update { it.copy(bannerMessage = "Added weekly class \"$title\".") }
    }
  }

  fun updateWeeklyClass(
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
    if (title.isBlank()) return
    viewModelScope.launch {
      repository.updateWeeklyClass(
        classId = classId,
        kidId = kidId,
        title = title,
        subject = subject,
        teacherOrLocation = teacherOrLocation,
        dayOfWeek = dayOfWeek,
        startTime = startTime,
        endTime = endTime,
        category = category,
        notes = notes,
      )
      controls.update { it.copy(bannerMessage = "Updated weekly class \"${title.trim()}\".") }
    }
  }

  fun deleteWeeklyClass(classId: String) {
    viewModelScope.launch {
      repository.deleteWeeklyClass(classId)
    }
  }

  fun addSenderFilter(filter: String) {
    viewModelScope.launch {
      repository.addSenderFilter(filter)
    }
  }

  fun removeSenderFilter(filter: String) {
    viewModelScope.launch {
      repository.removeSenderFilter(filter)
    }
  }

  fun setPreferGeminiNano(enabled: Boolean) {
    viewModelScope.launch {
      repository.setPreferGeminiNano(enabled)
      controls.update {
        it.copy(
          bannerMessage = if (enabled) {
            "On-Device Gemini Nano enabled (100% local, no cloud API)."
          } else {
            "Switched to offline rule-based smart parser."
          },
        )
      }
    }
  }

  fun setClassRemindersEnabled(enabled: Boolean) {
    viewModelScope.launch {
      repository.setClassRemindersEnabled(enabled)
      controls.update {
        it.copy(
          bannerMessage = if (enabled) {
            "Class notifications turned on — reminders set 1 hr before every class."
          } else {
            "Class notifications turned off."
          },
        )
      }
    }
  }

  fun setSkipSchoolOnLcpsHolidays(enabled: Boolean) {
    viewModelScope.launch {
      repository.setSkipSchoolOnLcpsHolidays(enabled)
    }
  }

  fun hasSavedEmailPassword(email: String): Boolean {
    return repository.hasSavedEmailPassword(email)
  }

  fun clearEmailTestResult() {
    controls.update { it.copy(emailTestResult = null) }
  }

  fun testEmailConnection(
    email: String,
    host: String,
    port: Int,
    appPassword: String,
  ) {
    viewModelScope.launch {
      controls.update { it.copy(isTestingEmail = true, emailTestResult = null) }
      val result = repository.testEmailConnection(email, host, port, appPassword)
      controls.update {
        it.copy(
          isTestingEmail = false,
          emailTestResult = result,
        )
      }
    }
  }

  fun saveEmailAccount(
    emailAddress: String,
    provider: EmailProviderPreset,
    imapHost: String,
    imapPort: Int,
    appPassword: String,
    autoSyncEnabled: Boolean,
    syncIntervalHours: Long,
    triggerImmediateSync: Boolean = true,
  ) {
    if (emailAddress.isBlank()) return
    viewModelScope.launch {
      repository.saveEmailAccountConfig(
        emailAddress = emailAddress,
        provider = provider,
        imapHost = imapHost,
        imapPort = imapPort,
        appPassword = appPassword,
        autoSyncEnabled = autoSyncEnabled,
        syncIntervalHours = syncIntervalHours,
      )
      controls.update {
        it.copy(
          emailTestResult = null,
          bannerMessage = "Saved email ${emailAddress.trim()} for auto-sync.",
        )
      }
      if (triggerImmediateSync && (appPassword.isNotBlank() || repository.hasSavedEmailPassword(emailAddress))) {
        syncConfiguredEmailNow()
      }
    }
  }

  fun skipInitialEmailSetup() {
    viewModelScope.launch {
      repository.skipInitialEmailSetup()
    }
  }

  fun disconnectEmailAccount() {
    viewModelScope.launch {
      repository.disconnectEmailAccount()
      controls.update {
        it.copy(
          emailTestResult = null,
          bannerMessage = "Email account disconnected and auto-sync stopped.",
        )
      }
    }
  }

  fun setEmailAutoSyncEnabled(enabled: Boolean) {
    viewModelScope.launch {
      repository.setEmailAutoSyncEnabled(enabled)
      controls.update {
        it.copy(
          bannerMessage = if (enabled) "Email auto-sync turned ON." else "Email auto-sync paused.",
        )
      }
    }
  }

  fun setEmailSyncIntervalHours(hours: Long) {
    viewModelScope.launch {
      repository.setEmailSyncIntervalHours(hours)
      controls.update {
        it.copy(bannerMessage = "Auto-sync interval updated to every $hours hour(s).")
      }
    }
  }

  fun syncConfiguredEmailNow() {
    viewModelScope.launch {
      controls.update { it.copy(isSyncingEmail = true) }
      runCatching {
        repository.syncConfiguredEmailNow()
      }.onSuccess { summary ->
        controls.update {
          it.copy(
            isSyncingEmail = false,
            bannerMessage = summary.statusMessage,
          )
        }
      }.onFailure { err ->
        controls.update {
          it.copy(
            isSyncingEmail = false,
            bannerMessage = "Email sync failed: ${err.localizedMessage ?: "Check IMAP credentials & internet."}",
          )
        }
      }
    }
  }

  // --- LCPS ParentVUE Actions ---

  fun hasSavedParentVuePassword(username: String): Boolean {
    return repository.hasSavedParentVuePassword(username)
  }

  fun clearParentVueTestResult() {
    controls.update { it.copy(parentVueTestResult = null) }
  }

  fun testParentVueConnection(
    portalUrl: String,
    username: String,
    password: String,
  ) {
    viewModelScope.launch {
      controls.update { it.copy(isTestingParentVue = true, parentVueTestResult = null) }
      val result = repository.testParentVueConnection(portalUrl, username, password)
      controls.update {
        it.copy(
          isTestingParentVue = false,
          parentVueTestResult = result,
        )
      }
    }
  }

  fun saveParentVueAccount(
    portalUrl: String,
    username: String,
    password: String,
    autoSyncEnabled: Boolean,
    syncIntervalHours: Long,
    syncClasses: Boolean,
    syncAssignments: Boolean,
    syncCalendar: Boolean,
    syncMessages: Boolean,
    triggerImmediateSync: Boolean = true,
  ) {
    if (username.isBlank()) return
    viewModelScope.launch {
      repository.saveParentVueConfig(
        portalUrl = portalUrl,
        username = username,
        password = password,
        autoSyncEnabled = autoSyncEnabled,
        syncIntervalHours = syncIntervalHours,
        syncClasses = syncClasses,
        syncAssignments = syncAssignments,
        syncCalendar = syncCalendar,
        syncMessages = syncMessages,
      )
      controls.update {
        it.copy(
          parentVueTestResult = null,
          bannerMessage = "Saved LCPS ParentVUE account (${username.trim()}).",
        )
      }
      if (triggerImmediateSync && (password.isNotBlank() || repository.hasSavedParentVuePassword(username))) {
        syncParentVueNow()
      }
    }
  }

  fun disconnectParentVue() {
    viewModelScope.launch {
      repository.disconnectParentVue()
      controls.update {
        it.copy(
          parentVueTestResult = null,
          bannerMessage = "LCPS ParentVUE disconnected.",
        )
      }
    }
  }

  fun setParentVueAutoSyncEnabled(enabled: Boolean) {
    viewModelScope.launch {
      repository.setParentVueAutoSyncEnabled(enabled)
      controls.update {
        it.copy(
          bannerMessage = if (enabled) "ParentVUE auto-sync turned ON." else "ParentVUE auto-sync paused.",
        )
      }
    }
  }

  fun setParentVueSyncIntervalHours(hours: Long) {
    viewModelScope.launch {
      repository.setParentVueSyncIntervalHours(hours)
      controls.update {
        it.copy(bannerMessage = "ParentVUE sync interval updated to every $hours hour(s).")
      }
    }
  }

  fun setParentVueModules(
    syncClasses: Boolean,
    syncAssignments: Boolean,
    syncCalendar: Boolean,
    syncMessages: Boolean,
  ) {
    viewModelScope.launch {
      repository.setParentVueModules(
        syncClasses = syncClasses,
        syncAssignments = syncAssignments,
        syncCalendar = syncCalendar,
        syncMessages = syncMessages,
      )
    }
  }

  fun syncParentVueNow() {
    viewModelScope.launch {
      controls.update { it.copy(isSyncingParentVue = true) }
      runCatching {
        repository.syncParentVueNow()
      }.onSuccess { summary ->
        controls.update {
          it.copy(
            isSyncingParentVue = false,
            bannerMessage = summary.statusMessage,
          )
        }
      }.onFailure { err ->
        controls.update {
          it.copy(
            isSyncingParentVue = false,
            bannerMessage = "ParentVUE sync failed: ${err.localizedMessage ?: "Check ParentVUE credentials & internet."}",
          )
        }
      }
    }
  }

  fun refreshOnDeviceAiStatus() {
    val engine = onDeviceAiEngine ?: return
    viewModelScope.launch {
      engine.refreshStatus()
    }
  }

  fun downloadOnDeviceAiModel() {
    val engine = onDeviceAiEngine ?: return
    viewModelScope.launch {
      val result = engine.downloadOnDeviceModel()
      controls.update { it.copy(bannerMessage = result.title) }
    }
  }

  fun handleSharedSchoolText(subject: String, body: String) {
    controls.update { it.copy(activeTab = KidPlanTab.AI_INBOX) }
    importPastedSchoolEmail(
      sender = "Shared to KidPlan",
      subject = subject.ifBlank { "Shared School Update" },
      body = body,
    )
  }

  fun importPastedSchoolEmail(
    sender: String,
    subject: String,
    body: String,
  ) {
    if (subject.isBlank() && body.isBlank()) return
    viewModelScope.launch {
      controls.update { it.copy(isProcessingAi = true) }
      val raw = RawGmailMessage(
        id = "ondevice_${UUID.randomUUID().toString().take(8)}",
        sender = sender.ifBlank { "School Update" },
        subject = subject.ifBlank { "School Update" },
        dateHeader = "",
        bodyText = body,
      )
      val summary = repository.ingestRawEmails(
        messages = listOf(raw),
        referenceDate = controls.value.selectedDate,
      )
      controls.update {
        it.copy(
          isProcessingAi = false,
          bannerMessage = summary.statusMessage,
        )
      }
    }
  }

  fun generateDailyBrief() {
    val engine = onDeviceAiEngine ?: return
    val ctrl = controls.value
    val db = repository.state.value
    val selectedDate = ctrl.selectedDate
    val selectedKidId = ctrl.selectedKidId
    val selectedDateIso = selectedDate.toString()
    val dayOfWeek = selectedDate.dayOfWeek.value

    val lcpsEvent = LcpsCalendar.eventForDate(selectedDate)
    val isSummerBreak = LcpsCalendar.isSummerBreak(selectedDate)
    val itemsForDay = db.scheduleItems.filter { item ->
      item.dateIso == selectedDateIso &&
        (selectedKidId == null || item.kidId == selectedKidId) &&
        item.itemType != ScheduleItemType.BREAK
    }
    val isBreakDay = (lcpsEvent?.isNoSchool == true) || isSummerBreak
    val classesForDay = db.weeklyClasses.filter { cls ->
      cls.dayOfWeek == dayOfWeek &&
        (selectedKidId == null || cls.kidId == selectedKidId) &&
        !(isBreakDay && cls.category == ClassCategory.SCHOOL_CORE)
    }
    val kidLabel = selectedKidId?.let { id -> db.kids.firstOrNull { it.id == id }?.name }
      ?: db.kids.joinToString(" & ") { it.name }.ifBlank { "Your Family" }

    viewModelScope.launch {
      controls.update { it.copy(isGeneratingBrief = true) }
      val brief = engine.generateDailyBrief(
        selectedDate = selectedDate,
        kidLabel = kidLabel,
        itemsForDay = itemsForDay,
        classesForDay = classesForDay,
        lcpsEvent = lcpsEvent,
        isSummerBreak = isSummerBreak,
        preferGeminiNano = db.aiConfig.preferGeminiNano,
      )
      controls.update {
        it.copy(
          isGeneratingBrief = false,
          dailyBrief = brief,
          dailyBriefDate = selectedDate,
          dailyBriefKidId = selectedKidId,
        )
      }
    }
  }

  class Factory(
    private val repository: KidPlanRepository,
    private val onDeviceAiEngine: OnDeviceAiEngine,
  ) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
      return KidPlanViewModel(repository, onDeviceAiEngine) as T
    }
  }
}
