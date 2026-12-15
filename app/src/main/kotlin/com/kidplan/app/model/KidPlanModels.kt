package com.kidplan.app.model

import kotlinx.serialization.Serializable

@Serializable
data class KidProfile(
  val id: String,
  val name: String,
  val grade: String,
  val school: String,
  val homeroomTeacher: String,
  val teacherEmail: String,
  val sectionCode: String = "",
  val avatarEmoji: String,
  val accentColorHex: Long,
  val starsEarned: Int = 0,
  val parentVueChildIntId: String? = null,
)

@Serializable
enum class ClassCategory(val label: String) {
  SCHOOL_CORE("School"),
  RSM_MATH("Math Program"),
  RSM_ENGLISH("English Program"),
  MUSIC("Music"),
  SPORTS("Sports"),
  CLUB("Activity"),
}

@Serializable
data class WeeklyClass(
  val id: String,
  val kidId: String,
  val title: String,
  val subject: String,
  val teacherOrLocation: String,
  /** ISO-8601 day of week: 1 = Monday .. 7 = Sunday */
  val dayOfWeek: Int,
  /** 24h HH:mm format, e.g. "07:50" or "18:05" */
  val startTime: String,
  /** 24h HH:mm format, e.g. "14:35" or "20:05" */
  val endTime: String,
  val category: ClassCategory = ClassCategory.SCHOOL_CORE,
  val notes: String = "",
)

@Serializable
enum class ScheduleItemType(val label: String) {
  HOMEWORK("Homework"),
  TEST("Test"),
  PROJECT("Project"),
  EVENT("School Event"),
  ACTION_REQUIRED("Parent Action"),
  TASK("Task"),
  BREAK("No School"),
}

@Serializable
enum class ItemPriority(val label: String) {
  HIGH("High"),
  MEDIUM("Medium"),
  LOW("Low"),
}

@Serializable
data class ScheduleItem(
  val id: String,
  val kidId: String,
  val title: String,
  val description: String = "",
  val itemType: ScheduleItemType,
  /** ISO date yyyy-MM-dd */
  val dateIso: String,
  /** Optional 24h HH:mm */
  val startTime: String? = null,
  /** Optional 24h HH:mm */
  val endTime: String? = null,
  val subject: String = "",
  val isCompleted: Boolean = false,
  val priority: ItemPriority = ItemPriority.MEDIUM,
  val sourceEmailId: String? = null,
  val sourceSender: String? = null,
  val sourceSubject: String? = null,
  val sourceDate: String? = null,
  val externalUrl: String? = null,
  val studyWords: List<String> = emptyList(),
)

@Serializable
data class SyncedEmailRecord(
  val id: String,
  val sender: String,
  val subject: String,
  val date: String,
  val matchedKidIds: List<String>,
  val extractedCount: Int,
  val summary: String,
  val syncedAtEpochMs: Long,
  val parserSource: String = "On-Device AI",
)

@Serializable
data class OnDeviceAiConfig(
  val preferGeminiNano: Boolean = true,
  val trackedSenders: List<String> = listOf(
    "lcps.org",
    "schoology.com",
    "mathschool.com",
    "parentsquare.com",
    "classdojo.com",
    "remind.com",
  ),
  val lastProcessedEpochMs: Long = 0L,
  val lastAiStatusNote: String = "100% On-Device AI ready — no cloud AI API required",
)

@Serializable
data class NotificationSettings(
  val classRemindersEnabled: Boolean = false,
  val leadTimeMinutes: Int = 60,
  val skipSchoolClassesOnLcpsHolidays: Boolean = true,
)

@Serializable
enum class EmailProviderPreset(
  val displayName: String,
  val defaultHost: String,
  val defaultPort: Int,
  val setupHint: String,
) {
  GMAIL(
    displayName = "Gmail",
    defaultHost = "imap.gmail.com",
    defaultPort = 993,
    setupHint = "Use a 16-character Google App Password from myaccount.google.com/apppasswords (requires 2-Step Verification).",
  ),
  OUTLOOK(
    displayName = "Outlook / Hotmail",
    defaultHost = "outlook.office365.com",
    defaultPort = 993,
    setupHint = "Enable IMAP and generate an App Password in Microsoft Account Security.",
  ),
  YAHOO(
    displayName = "Yahoo Mail",
    defaultHost = "imap.mail.yahoo.com",
    defaultPort = 993,
    setupHint = "Generate a third-party App Password in Yahoo Account Security settings.",
  ),
  ICLOUD(
    displayName = "iCloud Mail",
    defaultHost = "imap.mail.me.com",
    defaultPort = 993,
    setupHint = "Generate an App-Specific Password at appleid.apple.com.",
  ),
  CUSTOM(
    displayName = "Custom IMAP",
    defaultHost = "",
    defaultPort = 993,
    setupHint = "Enter your email provider's IMAP host and TLS/SSL port (usually 993).",
  ),
  ;

  companion object {
    fun inferFromEmail(email: String): EmailProviderPreset {
      val domain = email.trim().substringAfter("@", "").lowercase()
      return when {
        domain == "gmail.com" || domain == "googlemail.com" -> GMAIL
        domain == "outlook.com" || domain == "hotmail.com" || domain == "live.com" || domain == "msn.com" -> OUTLOOK
        domain == "yahoo.com" || domain == "ymail.com" || domain == "rocketmail.com" -> YAHOO
        domain == "icloud.com" || domain == "me.com" || domain == "mac.com" -> ICLOUD
        domain.isBlank() -> GMAIL
        else -> CUSTOM
      }
    }
  }
}

@Serializable
data class EmailSyncConfig(
  val emailAddress: String = "",
  val provider: EmailProviderPreset = EmailProviderPreset.GMAIL,
  val imapHost: String = EmailProviderPreset.GMAIL.defaultHost,
  val imapPort: Int = EmailProviderPreset.GMAIL.defaultPort,
  val autoSyncEnabled: Boolean = true,
  val syncIntervalHours: Long = 6L,
  val hasCompletedInitialSetup: Boolean = false,
  val lastSyncEpochMs: Long = 0L,
  val lastSyncStatus: String = "Select an email account to enable automatic background syncing.",
) {
  val isConfigured: Boolean
    get() = emailAddress.isNotBlank() && imapHost.isNotBlank()
}

@Serializable
data class ParentVueSyncConfig(
  val portalUrl: String = DEFAULT_LCPS_PORTAL_URL,
  val username: String = "",
  val autoSyncEnabled: Boolean = true,
  val syncIntervalHours: Long = 6L,
  val syncClasses: Boolean = true,
  val syncAssignments: Boolean = true,
  val syncCalendar: Boolean = true,
  val syncMessages: Boolean = true,
  val lastSyncEpochMs: Long = 0L,
  val lastSyncStatus: String = "Connect LCPS ParentVUE (portal.lcps.org) to auto-sync kids, classes, assignments, calendar, and teacher messages.",
  val linkedChildrenSummary: List<String> = emptyList(),
) {
  val isConfigured: Boolean
    get() = username.isNotBlank() && portalUrl.isNotBlank()

  companion object {
    const val DEFAULT_LCPS_PORTAL_URL = "https://portal.lcps.org"
  }
}

@Serializable
data class KidPlanDatabaseState(
  val kids: List<KidProfile> = emptyList(),
  val weeklyClasses: List<WeeklyClass> = emptyList(),
  val scheduleItems: List<ScheduleItem> = emptyList(),
  val syncedEmails: List<SyncedEmailRecord> = emptyList(),
  val aiConfig: OnDeviceAiConfig = OnDeviceAiConfig(),
  val emailSyncConfig: EmailSyncConfig = EmailSyncConfig(),
  val parentVueConfig: ParentVueSyncConfig = ParentVueSyncConfig(),
  val notificationSettings: NotificationSettings = NotificationSettings(),
)
