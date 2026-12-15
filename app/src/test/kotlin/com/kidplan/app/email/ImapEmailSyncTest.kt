package com.kidplan.app.email

import com.kidplan.app.data.KidPlanRepository
import com.kidplan.app.model.EmailProviderPreset
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64

class ImapEmailSyncTest {

  private class InMemoryCredentialStore : EmailCredentialStore {
    private var savedEmail: String? = null
    private var savedPassword: String? = null

    override fun savePassword(email: String, password: String) {
      savedEmail = email.trim().lowercase()
      savedPassword = password.trim()
    }

    override fun getPassword(email: String): String? {
      return if (savedEmail?.equals(email.trim(), ignoreCase = true) == true) savedPassword else null
    }

    override fun hasPassword(email: String): Boolean = !getPassword(email).isNullOrBlank()

    override fun clearPassword() {
      savedEmail = null
      savedPassword = null
    }
  }

  @Test
  fun infersEmailProviderPresetFromAddress() {
    assertEquals(EmailProviderPreset.GMAIL, EmailProviderPreset.inferFromEmail("parent@gmail.com"))
    assertEquals(EmailProviderPreset.OUTLOOK, EmailProviderPreset.inferFromEmail("family@outlook.com"))
    assertEquals(EmailProviderPreset.OUTLOOK, EmailProviderPreset.inferFromEmail("dad@hotmail.com"))
    assertEquals(EmailProviderPreset.YAHOO, EmailProviderPreset.inferFromEmail("mom@yahoo.com"))
    assertEquals(EmailProviderPreset.ICLOUD, EmailProviderPreset.inferFromEmail("user@icloud.com"))
    assertEquals(EmailProviderPreset.CUSTOM, EmailProviderPreset.inferFromEmail("parent@mydomain.org"))
  }

  @Test
  fun parsesMultipartMimeAndQuotedPrintableAndBase64() {
    val raw = """
      From: Teacher Name <teacher@lcps.org>
      Subject: Weekly =?UTF-8?B?TmV3c2xldHRlcg==?=
      Date: Thu, 10 Dec 2026 14:00:00 -0500
      Content-Type: multipart/alternative; boundary="abc123"

      --abc123
      Content-Type: text/plain; charset="UTF-8"
      Content-Transfer-Encoding: quoted-printable

      Upcoming dates:=0AFriday, December 18th: Winter Celebration 1:30 - 2:15 PM
      --abc123
      Content-Type: text/html; charset="UTF-8"

      <p>HTML fallback</p>
      --abc123--
    """.trimIndent()

    val headers = ImapMimeParser.parseHeaders(raw)
    assertEquals("Teacher Name <teacher@lcps.org>", headers["from"])
    assertEquals("Weekly Newsletter", headers["subject"])

    val body = ImapMimeParser.extractReadableBody(raw)
    assertTrue(body.contains("Winter Celebration 1:30 - 2:15 PM"))

    val encoded = Base64.getEncoder().encodeToString("Math Quiz Friday".toByteArray())
    assertEquals("Math Quiz Friday", ImapMimeParser.decodeTransferEncoding(encoded, "base64"))
  }

  @Test
  fun matchesSchoolSenderOrSubjectFilters() {
    val filters = listOf("lcps.org", "schoology.com")
    val kids = listOf("Alex", "Maya")

    assertTrue(ImapMimeParser.matchesSchoolFilter("coach@lcps.org", "Hello", filters, kids))
    assertTrue(ImapMimeParser.matchesSchoolFilter("random@example.com", "Alex field trip", filters, kids))
    assertFalse(ImapMimeParser.matchesSchoolFilter("promo@store.com", "50% off winter coats", filters, kids))
  }

  @Test
  fun repositorySupportsInitialSetupUpdatingEmailAndDisconnecting() = runTest {
    val store = InMemoryCredentialStore()
    val repo = KidPlanRepository(storageFile = null, credentialStore = store)

    assertFalse(repo.state.value.emailSyncConfig.hasCompletedInitialSetup)
    assertFalse(repo.state.value.emailSyncConfig.isConfigured)

    // Initial setup
    repo.saveEmailAccountConfig(
      emailAddress = "family1@gmail.com",
      provider = EmailProviderPreset.GMAIL,
      imapHost = "imap.gmail.com",
      imapPort = 993,
      appPassword = "abcd efgh ijkl mnop",
      autoSyncEnabled = true,
      syncIntervalHours = 6L,
    )
    assertTrue(repo.state.value.emailSyncConfig.hasCompletedInitialSetup)
    assertEquals("family1@gmail.com", repo.state.value.emailSyncConfig.emailAddress)
    assertTrue(repo.hasSavedEmailPassword("family1@gmail.com"))

    // Update email to a different account
    repo.saveEmailAccountConfig(
      emailAddress = "family2@outlook.com",
      provider = EmailProviderPreset.OUTLOOK,
      imapHost = "outlook.office365.com",
      imapPort = 993,
      appPassword = "new-app-password",
      autoSyncEnabled = true,
      syncIntervalHours = 2L,
    )
    assertEquals("family2@outlook.com", repo.state.value.emailSyncConfig.emailAddress)
    assertEquals(EmailProviderPreset.OUTLOOK, repo.state.value.emailSyncConfig.provider)
    assertEquals(2L, repo.state.value.emailSyncConfig.syncIntervalHours)
    assertEquals("new-app-password", store.getPassword("family2@outlook.com"))
    assertNull(store.getPassword("family1@gmail.com"))

    // Disconnect email
    repo.disconnectEmailAccount()
    assertFalse(repo.state.value.emailSyncConfig.isConfigured)
    assertFalse(repo.state.value.emailSyncConfig.autoSyncEnabled)
    assertNull(store.getPassword("family2@outlook.com"))
  }

  @Test
  fun parsesMultiLineImapSearchResponses() {
    val uids = ImapMimeParser.parseSearchLines(
      listOf(
        "* SEARCH 101 102 103",
        "* SEARCH 104 105",
      ),
    )
    assertEquals(listOf("101", "102", "103", "104", "105"), uids)
  }

  @Test
  fun ingestingEmailsWithNoKidsYetStillExtractsTasksAndCreatesDefaultStudent() = runTest {
    val repo = KidPlanRepository(storageFile = null)
    assertTrue(repo.state.value.kids.isEmpty())

    val email = com.kidplan.app.gmail.RawGmailMessage(
      id = "empty_kids_sync_1",
      sender = "teacher@lcps.org",
      subject = "December Class Update",
      dateHeader = "11 Dec 2026 10:00:00 -0500",
      bodyText = "Reminder: Science Test on Thursday, December 17.\nMath project due 12/15.",
    )

    val summary = repo.ingestRawEmails(
      messages = listOf(email),
      referenceDate = java.time.LocalDate.of(2026, 12, 11),
    )
    assertEquals(2, summary.newItemsAdded)
    assertEquals(1, repo.state.value.kids.size)
    assertEquals("Student", repo.state.value.kids.first().name)
    assertEquals(2, repo.state.value.scheduleItems.size)
  }
}
