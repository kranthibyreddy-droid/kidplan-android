package com.kidplan.app

import android.app.Application
import com.kidplan.app.ai.OnDeviceAiEngine
import com.kidplan.app.data.KidPlanRepository
import com.kidplan.app.email.ImapEmailSyncWorker
import com.kidplan.app.notifications.ClassReminderScheduler
import com.kidplan.app.parentvue.ParentVueSyncWorker

class KidPlanApplication : Application() {
  lateinit var onDeviceAiEngine: OnDeviceAiEngine
    private set

  lateinit var repository: KidPlanRepository
    private set

  override fun onCreate() {
    super.onCreate()
    onDeviceAiEngine = OnDeviceAiEngine()
    repository = KidPlanRepository.create(this, onDeviceAiEngine)
    ClassReminderScheduler.ensureNotificationChannel(this)
    ClassReminderScheduler.syncReminders(this, repository.state.value)
    ImapEmailSyncWorker.ensureNotificationChannel(this)
    ImapEmailSyncWorker.syncWorkSchedule(this, repository.state.value.emailSyncConfig)
    ParentVueSyncWorker.ensureNotificationChannel(this)
    ParentVueSyncWorker.syncWorkSchedule(this, repository.state.value.parentVueConfig)
  }

  override fun onTerminate() {
    onDeviceAiEngine.close()
    super.onTerminate()
  }
}
