package com.kidplan.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Checklist
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.PermanentDrawerSheet
import androidx.compose.material3.PermanentNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kidplan.app.model.KidProfile
import com.kidplan.app.model.ScheduleItem
import com.kidplan.app.model.WeeklyClass
import com.kidplan.app.ui.KidPlanTab
import com.kidplan.app.ui.KidPlanUiState
import com.kidplan.app.ui.KidPlanViewModel
import com.kidplan.app.ui.components.KidSwitcherBar
import com.kidplan.app.ui.theme.AdaptiveLayoutSpec
import com.kidplan.app.ui.theme.rememberAdaptiveLayoutSpec

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KidPlanApp(
  viewModel: KidPlanViewModel,
) {
  val uiState by viewModel.uiState.collectAsStateWithLifecycle()
  val snackbarHostState = remember { SnackbarHostState() }

  var showAddTaskDialog by remember { mutableStateOf(false) }
  var showAddClassDialog by remember { mutableStateOf(false) }
  var showUpdateEmailDialog by remember { mutableStateOf(false) }
  var showParentVueDialog by remember { mutableStateOf(false) }
  var showAddKidDialog by remember { mutableStateOf(false) }
  var editingKid by remember { mutableStateOf<KidProfile?>(null) }
  var editingScheduleItem by remember { mutableStateOf<ScheduleItem?>(null) }
  var editingWeeklyClass by remember { mutableStateOf<WeeklyClass?>(null) }

  LaunchedEffect(uiState.bannerMessage) {
    val message = uiState.bannerMessage ?: return@LaunchedEffect
    snackbarHostState.showSnackbar(message)
    viewModel.dismissBanner()
  }

  // First-time initial setup: let user choose which email account to sync (or skip)
  if (!uiState.db.emailSyncConfig.hasCompletedInitialSetup) {
    InitialEmailSetupScreen(
      initialConfig = uiState.db.emailSyncConfig,
      isTesting = uiState.isTestingEmail,
      testResult = uiState.emailTestResult,
      onTestConnection = viewModel::testEmailConnection,
      onSaveAccount = { email, provider, host, port, password, autoSync, interval ->
        viewModel.saveEmailAccount(
          emailAddress = email,
          provider = provider,
          imapHost = host,
          imapPort = port,
          appPassword = password,
          autoSyncEnabled = autoSync,
          syncIntervalHours = interval,
          triggerImmediateSync = true,
        )
      },
      onSkip = viewModel::skipInitialEmailSetup,
    )
    return
  }

  val showAddFab = uiState.activeTab != KidPlanTab.AI_INBOX && uiState.activeTab != KidPlanTab.SETTINGS
  val onPrimaryAddClick: () -> Unit = {
    if (uiState.db.kids.isEmpty()) {
      showAddKidDialog = true
    } else if (uiState.activeTab == KidPlanTab.CLASSES) {
      showAddClassDialog = true
    } else {
      showAddTaskDialog = true
    }
  }
  val addActionLabel = when {
    uiState.db.kids.isEmpty() -> "Add Kid"
    uiState.activeTab == KidPlanTab.CLASSES -> "Add Class"
    else -> "Add Task"
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val layoutSpec = rememberAdaptiveLayoutSpec(maxWidth = maxWidth, maxHeight = maxHeight)

    when {
      // Large tablets & landscape tablets (>= 840dp): Permanent Navigation Drawer
      layoutSpec.usePermanentDrawer -> {
        PermanentNavigationDrawer(
          drawerContent = {
            PermanentDrawerSheet(
              modifier = Modifier.width(232.dp),
              drawerContainerColor = MaterialTheme.colorScheme.surface,
            ) {
              Column(
                modifier = Modifier
                  .fillMaxHeight()
                  .padding(horizontal = 12.dp, vertical = 16.dp),
              ) {
                // KP Brand Header
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                ) {
                  Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(38.dp),
                  ) {
                    Box(contentAlignment = Alignment.Center) {
                      Text(
                        text = "KP",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onPrimary,
                      )
                    }
                  }
                  Spacer(modifier = Modifier.width(10.dp))
                  Column {
                    Text(
                      text = "KidPlan",
                      style = MaterialTheme.typography.titleMedium,
                      fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                      text = "On-Device AI • LCPS",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                }

                Spacer(modifier = Modifier.height(14.dp))

                if (showAddFab) {
                  ExtendedFloatingActionButton(
                    onClick = onPrimaryAddClick,
                    icon = { Icon(Icons.Default.Add, contentDescription = null) },
                    text = { Text(addActionLabel, fontWeight = FontWeight.SemiBold) },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                  )
                  Spacer(modifier = Modifier.height(14.dp))
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
                Spacer(modifier = Modifier.height(10.dp))

                KidPlanTab.entries.forEach { tab ->
                  NavigationDrawerItem(
                    selected = uiState.activeTab == tab,
                    onClick = { viewModel.selectTab(tab) },
                    icon = { Icon(tabIcon(tab), contentDescription = null) },
                    label = { Text(tab.label, fontWeight = FontWeight.SemiBold) },
                    modifier = Modifier.padding(vertical = 2.dp),
                  )
                }
              }
            }
          },
        ) {
          Scaffold(
            topBar = {
              TopAppBar(
                title = {
                  Text(
                    text = uiState.activeTab.label,
                    fontWeight = FontWeight.ExtraBold,
                    style = MaterialTheme.typography.titleLarge,
                  )
                },
                actions = {
                  IconButton(
                    onClick = { viewModel.selectTab(KidPlanTab.AI_INBOX) },
                  ) {
                    Icon(
                      imageVector = Icons.Default.AutoAwesome,
                      contentDescription = "Open On-Device AI Inbox",
                    )
                  }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                  containerColor = MaterialTheme.colorScheme.background,
                ),
              )
            },
            snackbarHost = { SnackbarHost(snackbarHostState) },
          ) { innerPadding ->
            KidPlanMainContent(
              uiState = uiState,
              layoutSpec = layoutSpec,
              viewModel = viewModel,
              onEditClass = { editingWeeklyClass = it },
              onEditItem = { editingScheduleItem = it },
              onOpenUpdateEmailDialog = {
                viewModel.clearEmailTestResult()
                showUpdateEmailDialog = true
              },
              onOpenParentVueDialog = {
                viewModel.clearParentVueTestResult()
                showParentVueDialog = true
              },
              onOpenAddKidDialog = { showAddKidDialog = true },
              onEditKid = { editingKid = it },
              modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            )
          }
        }
      }

      // Medium screens (600–839dp: small tablets, foldables, landscape phones): Navigation Rail
      layoutSpec.useNavigationRail -> {
        Scaffold(
          topBar = {
            TopAppBar(
              title = {
                Text(
                  text = "KidPlan",
                  fontWeight = FontWeight.ExtraBold,
                  style = MaterialTheme.typography.titleLarge,
                )
              },
              actions = {
                IconButton(
                  onClick = { viewModel.selectTab(KidPlanTab.AI_INBOX) },
                ) {
                  Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = "Open On-Device AI Inbox",
                  )
                }
              },
              colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
              ),
            )
          },
          snackbarHost = { SnackbarHost(snackbarHostState) },
        ) { innerPadding ->
          Row(
            modifier = Modifier
              .fillMaxSize()
              .padding(innerPadding),
          ) {
            NavigationRail(
              containerColor = MaterialTheme.colorScheme.surface,
              header = {
                if (showAddFab) {
                  FloatingActionButton(
                    onClick = onPrimaryAddClick,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(top = 8.dp, bottom = 6.dp),
                  ) {
                    Icon(Icons.Default.Add, contentDescription = addActionLabel)
                  }
                }
              },
            ) {
              Column(
                modifier = Modifier.fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.Top),
              ) {
                KidPlanTab.entries.forEach { tab ->
                  NavigationRailItem(
                    selected = uiState.activeTab == tab,
                    onClick = { viewModel.selectTab(tab) },
                    icon = { Icon(tabIcon(tab), contentDescription = null) },
                    label = { Text(tab.label) },
                  )
                }
              }
            }
            VerticalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))
            KidPlanMainContent(
              uiState = uiState,
              layoutSpec = layoutSpec,
              viewModel = viewModel,
              onEditClass = { editingWeeklyClass = it },
              onEditItem = { editingScheduleItem = it },
              onOpenUpdateEmailDialog = {
                viewModel.clearEmailTestResult()
                showUpdateEmailDialog = true
              },
              onOpenParentVueDialog = {
                viewModel.clearParentVueTestResult()
                showParentVueDialog = true
              },
              onOpenAddKidDialog = { showAddKidDialog = true },
              onEditKid = { editingKid = it },
              modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
            )
          }
        }
      }

      // Compact screens (< 600dp: Phones in portrait): Bottom Navigation Bar
      else -> {
        Scaffold(
          topBar = {
            CenterAlignedTopAppBar(
              title = {
                Text(
                  text = "KidPlan",
                  fontWeight = FontWeight.ExtraBold,
                  style = MaterialTheme.typography.titleLarge,
                )
              },
              actions = {
                IconButton(
                  onClick = { viewModel.selectTab(KidPlanTab.AI_INBOX) },
                ) {
                  Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = "Open On-Device AI Inbox",
                  )
                }
              },
              colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
              ),
            )
          },
          snackbarHost = { SnackbarHost(snackbarHostState) },
          floatingActionButton = {
            if (showAddFab) {
              FloatingActionButton(
                onClick = onPrimaryAddClick,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
              ) {
                Icon(
                  imageVector = Icons.Default.Add,
                  contentDescription = addActionLabel,
                )
              }
            }
          },
          bottomBar = {
            NavigationBar {
              KidPlanTab.entries.forEach { tab ->
                NavigationBarItem(
                  selected = uiState.activeTab == tab,
                  onClick = { viewModel.selectTab(tab) },
                  icon = { Icon(tabIcon(tab), contentDescription = null) },
                  label = { Text(tab.label) },
                )
              }
            }
          },
        ) { innerPadding ->
          KidPlanMainContent(
            uiState = uiState,
            layoutSpec = layoutSpec,
            viewModel = viewModel,
            onEditClass = { editingWeeklyClass = it },
            onEditItem = { editingScheduleItem = it },
            onOpenUpdateEmailDialog = {
              viewModel.clearEmailTestResult()
              showUpdateEmailDialog = true
            },
            onOpenParentVueDialog = {
              viewModel.clearParentVueTestResult()
              showParentVueDialog = true
            },
            onOpenAddKidDialog = { showAddKidDialog = true },
            onEditKid = { editingKid = it },
            modifier = Modifier
              .fillMaxSize()
              .padding(innerPadding),
          )
        }
      }
    }
  }

  if (showAddTaskDialog) {
    AddTaskOrEventDialog(
      kids = uiState.db.kids,
      defaultKidId = uiState.selectedKidId,
      defaultDate = uiState.selectedDate,
      onDismiss = { showAddTaskDialog = false },
      onSave = viewModel::addCustomItem,
    )
  }

  editingScheduleItem?.let { targetItem ->
    AddTaskOrEventDialog(
      kids = uiState.db.kids,
      defaultKidId = targetItem.kidId,
      defaultDate = runCatching { java.time.LocalDate.parse(targetItem.dateIso) }.getOrDefault(uiState.selectedDate),
      existingItem = targetItem,
      onDismiss = { editingScheduleItem = null },
      onSave = { kidId, title, description, itemType, dateIso, startTime, endTime, subject, priority ->
        viewModel.updateScheduleItem(
          itemId = targetItem.id,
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
      },
    )
  }

  if (showAddClassDialog) {
    AddWeeklyClassDialog(
      kids = uiState.db.kids,
      defaultKidId = uiState.selectedKidId,
      defaultDayOfWeek = uiState.selectedClassDayOfWeek,
      onDismiss = { showAddClassDialog = false },
      onSave = viewModel::addWeeklyClass,
    )
  }

  editingWeeklyClass?.let { targetClass ->
    AddWeeklyClassDialog(
      kids = uiState.db.kids,
      defaultKidId = targetClass.kidId,
      defaultDayOfWeek = targetClass.dayOfWeek,
      existingClass = targetClass,
      onDismiss = { editingWeeklyClass = null },
      onSave = { kidId, title, subject, teacherOrLocation, dayOfWeek, startTime, endTime, category, notes ->
        viewModel.updateWeeklyClass(
          classId = targetClass.id,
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
      },
    )
  }
  if (showUpdateEmailDialog) {
    val cfg = uiState.db.emailSyncConfig
    UpdateEmailAccountDialog(
      currentConfig = cfg,
      hasExistingPasswordForCurrentEmail = viewModel.hasSavedEmailPassword(cfg.emailAddress),
      isTesting = uiState.isTestingEmail,
      testResult = uiState.emailTestResult,
      onTestConnection = viewModel::testEmailConnection,
      onSaveAccount = { email, provider, host, port, password, autoSync, interval ->
        viewModel.saveEmailAccount(
          emailAddress = email,
          provider = provider,
          imapHost = host,
          imapPort = port,
          appPassword = password,
          autoSyncEnabled = autoSync,
          syncIntervalHours = interval,
          triggerImmediateSync = true,
        )
      },
      onDisconnect = viewModel::disconnectEmailAccount,
      onDismiss = { showUpdateEmailDialog = false },
    )
  }
  if (showParentVueDialog) {
    val pvCfg = uiState.db.parentVueConfig
    ParentVueConfigDialog(
      currentConfig = pvCfg,
      hasExistingPasswordForCurrentUser = viewModel.hasSavedParentVuePassword(pvCfg.username),
      isTesting = uiState.isTestingParentVue,
      testResult = uiState.parentVueTestResult,
      onTestConnection = viewModel::testParentVueConnection,
      onSaveAccount = { portalUrl, username, password, autoSync, interval, classes, assignments, calendar, messages ->
        viewModel.saveParentVueAccount(
          portalUrl = portalUrl,
          username = username,
          password = password,
          autoSyncEnabled = autoSync,
          syncIntervalHours = interval,
          syncClasses = classes,
          syncAssignments = assignments,
          syncCalendar = calendar,
          syncMessages = messages,
          triggerImmediateSync = true,
        )
      },
      onDisconnect = viewModel::disconnectParentVue,
      onDismiss = { showParentVueDialog = false },
    )
  }
  if (showAddKidDialog) {
    KidProfileEditorDialog(
      onDismiss = { showAddKidDialog = false },
      onSave = viewModel::addKid,
    )
  }

  editingKid?.let { targetKid ->
    KidProfileEditorDialog(
      existingKid = targetKid,
      onDismiss = { editingKid = null },
      onSave = { name, grade, school, teacher, teacherEmail, emoji, colorHex ->
        viewModel.updateKid(
          kidId = targetKid.id,
          name = name,
          grade = grade,
          school = school,
          homeroomTeacher = teacher,
          teacherEmail = teacherEmail,
          avatarEmoji = emoji,
          accentColorHex = colorHex,
        )
      },
    )
  }
}

@Composable
private fun KidPlanMainContent(
  uiState: KidPlanUiState,
  layoutSpec: AdaptiveLayoutSpec,
  viewModel: KidPlanViewModel,
  onEditClass: (WeeklyClass) -> Unit,
  onEditItem: (ScheduleItem) -> Unit,
  onOpenUpdateEmailDialog: () -> Unit,
  onOpenParentVueDialog: () -> Unit,
  onOpenAddKidDialog: () -> Unit,
  onEditKid: (KidProfile) -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier) {
    if (uiState.activeTab != KidPlanTab.AI_INBOX && uiState.activeTab != KidPlanTab.SETTINGS) {
      KidSwitcherBar(
        kids = uiState.db.kids,
        selectedKidId = uiState.selectedKidId,
        onSelectKid = viewModel::selectKid,
        horizontalPadding = layoutSpec.horizontalPadding,
      )
    }

    when (uiState.activeTab) {
      KidPlanTab.TODAY -> TodayScheduleScreen(
        uiState = uiState,
        layoutSpec = layoutSpec,
        onSelectDate = viewModel::selectDate,
        onSelectMonth = viewModel::selectMonth,
        onToggleCalendarMode = viewModel::toggleCalendarViewMode,
        onJumpToToday = viewModel::jumpToToday,
        onGenerateDailyBrief = viewModel::generateDailyBrief,
        onToggleComplete = viewModel::toggleItemCompleted,
        onEditItem = onEditItem,
        onDeleteItem = viewModel::deleteScheduleItem,
        onEditClass = onEditClass,
        onDeleteClass = viewModel::deleteWeeklyClass,
      )
      KidPlanTab.TASKS -> TasksScreen(
        uiState = uiState,
        layoutSpec = layoutSpec,
        onSelectFilter = viewModel::selectTaskFilter,
        onToggleComplete = viewModel::toggleItemCompleted,
        onEditItem = onEditItem,
        onDeleteItem = viewModel::deleteScheduleItem,
      )
      KidPlanTab.CLASSES -> ClassesScreen(
        uiState = uiState,
        layoutSpec = layoutSpec,
        onSelectDay = viewModel::selectClassDay,
        onEditClass = onEditClass,
        onDeleteClass = viewModel::deleteWeeklyClass,
      )
      KidPlanTab.AI_INBOX -> AiInboxScreen(
        uiState = uiState,
        layoutSpec = layoutSpec,
        onParseSchoolNote = viewModel::importPastedSchoolEmail,
        onRefreshAiStatus = viewModel::refreshOnDeviceAiStatus,
        onDownloadAiModel = viewModel::downloadOnDeviceAiModel,
        onSyncEmailNow = viewModel::syncConfiguredEmailNow,
        onOpenUpdateEmailDialog = onOpenUpdateEmailDialog,
        onSyncParentVueNow = viewModel::syncParentVueNow,
        onOpenParentVueDialog = onOpenParentVueDialog,
      )
      KidPlanTab.SETTINGS -> SettingsScreen(
        uiState = uiState,
        layoutSpec = layoutSpec,
        onToggleClassReminders = viewModel::setClassRemindersEnabled,
        onToggleSkipSchoolOnHolidays = viewModel::setSkipSchoolOnLcpsHolidays,
        onTogglePreferGeminiNano = viewModel::setPreferGeminiNano,
        onRefreshAiStatus = viewModel::refreshOnDeviceAiStatus,
        onDownloadAiModel = viewModel::downloadOnDeviceAiModel,
        onToggleEmailAutoSync = viewModel::setEmailAutoSyncEnabled,
        onSelectEmailSyncInterval = viewModel::setEmailSyncIntervalHours,
        onSyncEmailNow = viewModel::syncConfiguredEmailNow,
        onOpenUpdateEmailDialog = onOpenUpdateEmailDialog,
        onToggleParentVueAutoSync = viewModel::setParentVueAutoSyncEnabled,
        onSelectParentVueSyncInterval = viewModel::setParentVueSyncIntervalHours,
        onToggleParentVueModules = viewModel::setParentVueModules,
        onSyncParentVueNow = viewModel::syncParentVueNow,
        onOpenParentVueDialog = onOpenParentVueDialog,
        onAddSenderFilter = viewModel::addSenderFilter,
        onRemoveSenderFilter = viewModel::removeSenderFilter,
        onAddKid = onOpenAddKidDialog,
        onEditKid = onEditKid,
        onDeleteKid = viewModel::deleteKid,
        onLoadSampleData = viewModel::loadSampleDemoData,
        onShowMessage = viewModel::showMessage,
      )
    }
  }
}

private fun tabIcon(tab: KidPlanTab): ImageVector = when (tab) {
  KidPlanTab.TODAY -> Icons.Default.CalendarToday
  KidPlanTab.TASKS -> Icons.Default.Checklist
  KidPlanTab.CLASSES -> Icons.Default.School
  KidPlanTab.AI_INBOX -> Icons.Default.AutoAwesome
  KidPlanTab.SETTINGS -> Icons.Default.Settings
}
