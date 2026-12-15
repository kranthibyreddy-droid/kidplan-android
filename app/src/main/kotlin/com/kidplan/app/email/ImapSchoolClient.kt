package com.kidplan.app.email

import com.kidplan.app.gmail.RawGmailMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStreamWriter
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Base64
import java.util.Locale
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

data class ImapConnectionTestResult(
  val success: Boolean,
  val message: String,
)

data class ImapFetchBatchResult(
  val messages: List<RawGmailMessage>,
  val candidateCount: Int,
  val folderSearched: String,
)

/**
 * Pure-Kotlin TLS IMAP4rev1 client (port 993) that fetches recent school emails from any
 * standard email provider (Gmail, Outlook, Yahoo, iCloud, custom IMAP) so KidPlan can
 * parse them 100% on-device with Gemini Nano — no Google Cloud Console or Cloud AI required.
 */
class ImapSchoolClient {

  suspend fun testConnection(
    host: String,
    port: Int,
    email: String,
    password: String,
  ): ImapConnectionTestResult = withContext(Dispatchers.IO) {
    runCatching {
      openSession(host, port).use { session ->
        session.login(email, password)
        session.selectFolderReadOnly("INBOX")
        session.logout()
      }
      ImapConnectionTestResult(
        success = true,
        message = "Connected to $email ($host) successfully!",
      )
    }.getOrElse { err ->
      ImapConnectionTestResult(
        success = false,
        message = friendlyErrorMessage(err, host),
      )
    }
  }

  suspend fun fetchRecentSchoolEmails(
    host: String,
    port: Int,
    email: String,
    password: String,
    senderFilters: List<String>,
    kidNames: List<String>,
    lookbackDays: Int = 30,
    maxMessages: Int = 25,
  ): ImapFetchBatchResult = withContext(Dispatchers.IO) {
    openSession(host, port).use { session ->
      session.login(email, password)

      // On Gmail, [Gmail]/All Mail also includes school emails auto-labeled or archived out of INBOX.
      val isGmail = host.contains("gmail", ignoreCase = true)
      val folder = if (isGmail && session.trySelectFolderReadOnly("[Gmail]/All Mail")) {
        "[Gmail]/All Mail"
      } else {
        session.selectFolderReadOnly("INBOX")
        "INBOX"
      }

      val sinceDate = LocalDate.now().minusDays(lookbackDays.toLong())
      val candidateUids = linkedSetOf<String>()

      // 1. Server-side IMAP UID SEARCH for every tracked sender & school keyword (fast even on huge inboxes!)
      val cleanSenders = senderFilters.map { it.trim() }.filter { it.isNotBlank() }.take(10)
      for (sender in cleanSenders) {
        candidateUids += session.searchSinceFrom(sinceDate, sender)
      }
      for (kidName in kidNames.map { it.trim() }.filter { it.length >= 2 }.take(6)) {
        candidateUids += session.searchSinceSubject(sinceDate, kidName)
      }
      for (keyword in listOf("homework", "newsletter", "quiz", "test", "school", "class")) {
        candidateUids += session.searchSinceSubject(sinceDate, keyword)
      }

      // 2. Also include the latest 40 messages from the timeframe so nothing with an unusual subject is missed
      val recentUids = session.searchSince(sinceDate)
      candidateUids += recentUids.takeLast(40)

      // Sort descending by numeric UID (newest first)
      val sortedUids = candidateUids
        .sortedByDescending { it.toLongOrNull() ?: 0L }
        .take(80)

      val matched = mutableListOf<RawGmailMessage>()
      for (uid in sortedUids) {
        if (matched.size >= maxMessages) break
        val headersRaw = runCatching { session.fetchHeaders(uid) }.getOrNull().orEmpty()
        if (headersRaw.isBlank()) continue
        val headers = ImapMimeParser.parseHeaders(headersRaw)
        val sender = headers["from"].orEmpty()
        val subject = headers["subject"].orEmpty()
        val date = headers["date"].orEmpty()

        if (!ImapMimeParser.matchesSchoolFilter(sender, subject, senderFilters, kidNames)) {
          continue
        }

        // Fetch full headers + first 96 KB of body text so large PDF/photo attachments never drop the email!
        val fullHeadersAndText = runCatching { session.fetchHeaderAndPartialText(uid) }.getOrNull().orEmpty()
        if (fullHeadersAndText.isBlank()) continue
        val bodyText = ImapMimeParser.extractReadableBody(fullHeadersAndText)
        if (bodyText.isBlank()) continue

        matched += RawGmailMessage(
          id = "imap_${email.lowercase(Locale.US).hashCode()}_$uid",
          sender = sender,
          subject = subject,
          dateHeader = date,
          bodyText = bodyText,
          snippet = bodyText.take(200),
        )
      }

      runCatching { session.logout() }
      ImapFetchBatchResult(
        messages = matched,
        candidateCount = sortedUids.size,
        folderSearched = folder,
      )
    }
  }

  private fun openSession(host: String, port: Int): ImapTlsSession {
    val cleanHost = host.trim()
    if (cleanHost.isBlank()) throw IOException("IMAP server host is blank.")
    val factory = SSLSocketFactory.getDefault() as SSLSocketFactory
    val socket = factory.createSocket() as SSLSocket
    socket.connect(InetSocketAddress(cleanHost, port.coerceIn(1, 65535)), 15_000)
    socket.soTimeout = 25_000
    socket.startHandshake()
    return ImapTlsSession(socket)
  }

  private fun friendlyErrorMessage(err: Throwable, host: String): String {
    val raw = err.message.orEmpty()
    return when {
      raw.contains("AUTHENTICATIONFAILED", ignoreCase = true) ||
        raw.contains("Invalid credentials", ignoreCase = true) ||
        raw.contains("LOGIN failed", ignoreCase = true) ||
        raw.contains("NO ", ignoreCase = true) ->
        "Login failed for $host. Double-check your email and use an App Password (not your regular login password)."
      raw.contains("Unable to resolve host", ignoreCase = true) ||
        raw.contains("UnknownHost", ignoreCase = true) ->
        "Could not reach IMAP server \"$host\". Check your internet connection and server host."
      else -> raw.ifBlank { "Unable to connect to $host." }
    }
  }
}

private class ImapTlsSession(
  private val socket: SSLSocket,
) : AutoCloseable {
  private val input = BufferedInputStream(socket.inputStream)
  private val writer = OutputStreamWriter(socket.outputStream, StandardCharsets.UTF_8)
  private var tagCounter = 1

  init {
    val greeting = readLineCrLf()
    if (!greeting.startsWith("* OK", ignoreCase = true)) {
      throw IOException("Unexpected IMAP greeting: $greeting")
    }
  }

  fun login(email: String, password: String) {
    val cleanPass = password.replace(" ", "")
    val response = executeCommand("LOGIN ${quoteImap(email.trim())} ${quoteImap(cleanPass)}")
    if (!response.isOk) {
      throw IOException("IMAP LOGIN failed: ${response.statusLine}")
    }
  }

  fun selectFolderReadOnly(folder: String) {
    val response = executeCommand("EXAMINE ${quoteImap(folder)}")
    if (!response.isOk) {
      throw IOException("Could not open $folder: ${response.statusLine}")
    }
  }

  fun trySelectFolderReadOnly(folder: String): Boolean {
    return runCatching {
      val response = executeCommand("EXAMINE ${quoteImap(folder)}")
      response.isOk
    }.getOrDefault(false)
  }

  fun searchSince(sinceDate: LocalDate): List<String> {
    val imapDate = sinceDate.format(DateTimeFormatter.ofPattern("dd-MMM-yyyy", Locale.US))
    return parseSearchUids(executeCommand("UID SEARCH SINCE $imapDate"))
  }

  fun searchSinceFrom(sinceDate: LocalDate, fromQuery: String): List<String> {
    val imapDate = sinceDate.format(DateTimeFormatter.ofPattern("dd-MMM-yyyy", Locale.US))
    return runCatching {
      parseSearchUids(executeCommand("UID SEARCH SINCE $imapDate FROM ${quoteImap(fromQuery)}"))
    }.getOrDefault(emptyList())
  }

  fun searchSinceSubject(sinceDate: LocalDate, subjectQuery: String): List<String> {
    val imapDate = sinceDate.format(DateTimeFormatter.ofPattern("dd-MMM-yyyy", Locale.US))
    return runCatching {
      parseSearchUids(executeCommand("UID SEARCH SINCE $imapDate SUBJECT ${quoteImap(subjectQuery)}"))
    }.getOrDefault(emptyList())
  }

  fun fetchHeaders(uid: String): String {
    val response = executeCommand("UID FETCH $uid (BODY.PEEK[HEADER.FIELDS (FROM SUBJECT DATE CONTENT-TYPE)])")
    return response.literals.firstOrNull().orEmpty()
  }

  /**
   * Fetches full MIME headers plus up to 96 KB of body text so newsletters with multi-MB
   * photos or PDF attachments are fetched quickly without blowing memory or being skipped.
   */
  fun fetchHeaderAndPartialText(uid: String): String {
    val headerResp = executeCommand("UID FETCH $uid (BODY.PEEK[HEADER])")
    val headerText = headerResp.literals.firstOrNull().orEmpty()
    val bodyResp = executeCommand("UID FETCH $uid (BODY.PEEK[TEXT]<0.$PARTIAL_BODY_BYTES>)")
    val bodyText = bodyResp.literals.firstOrNull().orEmpty()
    if (headerText.isBlank()) return bodyText
    return "$headerText\r\n\r\n$bodyText"
  }

  fun logout() {
    runCatching { executeCommand("LOGOUT") }
  }

  override fun close() {
    runCatching { socket.close() }
  }

  private data class ImapCommandResponse(
    val isOk: Boolean,
    val statusLine: String,
    val lines: List<String>,
    val literals: List<String>,
  )

  private fun parseSearchUids(response: ImapCommandResponse): List<String> {
    if (!response.isOk) return emptyList()
    return ImapMimeParser.parseSearchLines(response.lines)
  }

  private fun executeCommand(command: String): ImapCommandResponse {
    val tag = "A%04d".format(tagCounter++)
    writer.write("$tag $command\r\n")
    writer.flush()

    val lines = mutableListOf<String>()
    val literals = mutableListOf<String>()

    while (true) {
      val line = readLineCrLf()
      if (line.startsWith("$tag ")) {
        val statusBody = line.removePrefix("$tag ").trim()
        val isOk = statusBody.startsWith("OK", ignoreCase = true)
        return ImapCommandResponse(isOk = isOk, statusLine = statusBody, lines = lines, literals = literals)
      }
      lines += line
      val literalMatch = LITERAL_SIZE_REGEX.find(line)
      if (literalMatch != null) {
        val byteCount = literalMatch.groupValues[1].toIntOrNull() ?: 0
        if (byteCount > 0 && byteCount <= MAX_LITERAL_BYTES) {
          val bytes = readExactBytes(byteCount)
          literals += String(bytes, StandardCharsets.UTF_8)
        } else if (byteCount > MAX_LITERAL_BYTES) {
          skipExactBytes(byteCount)
        }
      }
    }
  }

  private fun readLineCrLf(): String {
    val out = ByteArrayOutputStream()
    while (true) {
      val b = input.read()
      if (b == -1) {
        if (out.size() == 0) throw IOException("IMAP connection closed unexpectedly.")
        break
      }
      if (b == '\n'.code) break
      if (b != '\r'.code) out.write(b)
    }
    return out.toString(StandardCharsets.UTF_8.name())
  }

  private fun readExactBytes(count: Int): ByteArray {
    val buf = ByteArray(count)
    var readTotal = 0
    while (readTotal < count) {
      val n = input.read(buf, readTotal, count - readTotal)
      if (n <= 0) throw IOException("Unexpected EOF while reading IMAP literal.")
      readTotal += n
    }
    return buf
  }

  private fun skipExactBytes(count: Int) {
    var remaining = count
    val scratch = ByteArray(4096)
    while (remaining > 0) {
      val n = input.read(scratch, 0, minOf(remaining, scratch.size))
      if (n <= 0) break
      remaining -= n
    }
  }

  private fun quoteImap(value: String): String {
    val escaped = value.replace("\\", "\\\\").replace("\"", "\\\"")
    return "\"$escaped\""
  }

  companion object {
    private val LITERAL_SIZE_REGEX = Regex("\\{(\\d+)\\}$")
    private const val PARTIAL_BODY_BYTES = 98_304 // 96 KB of body text
    private const val MAX_LITERAL_BYTES = 512 * 1024 // 512 KB cap per literal
  }
}

/**
 * Pure Kotlin RFC 5322 / MIME header & body decoder for IMAP messages (100% JVM unit-testable).
 */
object ImapMimeParser {

  fun parseSearchLines(lines: List<String>): List<String> {
    return lines
      .filter { it.startsWith("* SEARCH", ignoreCase = true) }
      .flatMap { line ->
        line.substringAfter("SEARCH", "")
          .trim()
          .split(Regex("\\s+"))
          .filter { it.isNotEmpty() && it.all(Char::isDigit) }
      }
      .distinct()
  }

  fun matchesSchoolFilter(
    sender: String,
    subject: String,
    senderFilters: List<String>,
    kidNames: List<String>,
  ): Boolean {
    val cleanFilters = senderFilters.map { it.trim() }.filter { it.isNotBlank() }
    val cleanKids = kidNames.map { it.trim() }.filter { it.isNotBlank() }
    if (cleanFilters.isEmpty() && cleanKids.isEmpty()) return true

    val senderLower = sender.lowercase(Locale.US)
    val subjectLower = subject.lowercase(Locale.US)
    val senderMatched = cleanFilters.any { filter -> senderLower.contains(filter.lowercase(Locale.US)) } ||
      senderLower.contains(".edu") ||
      senderLower.contains(".k12.") ||
      senderLower.contains("school") ||
      senderLower.contains("teacher")
    val kidMatched = cleanKids.any { name -> subjectLower.contains(name.lowercase(Locale.US)) }
    val schoolKeywordMatched = SCHOOL_SUBJECT_KEYWORDS.any { kw -> subjectLower.contains(kw) }
    return senderMatched || kidMatched || schoolKeywordMatched
  }

  fun parseHeaders(rawHeaders: String): Map<String, String> {
    val result = linkedMapOf<String, String>()
    var currentKey: String? = null
    val currentVal = StringBuilder()

    fun flush() {
      val key = currentKey ?: return
      result[key] = decodeMimeWords(currentVal.toString().trim())
      currentKey = null
      currentVal.setLength(0)
    }

    for (line in rawHeaders.replace("\r\n", "\n").lines()) {
      if (line.isBlank()) break
      if ((line.startsWith(" ") || line.startsWith("\t")) && currentKey != null) {
        currentVal.append(" ").append(line.trim())
      } else {
        flush()
        val colon = line.indexOf(':')
        if (colon > 0) {
          currentKey = line.substring(0, colon).trim().lowercase(Locale.US)
          currentVal.append(line.substring(colon + 1).trim())
        }
      }
    }
    flush()
    return result
  }

  fun extractReadableBody(rawMimeMessage: String): String {
    val normalized = rawMimeMessage.replace("\r\n", "\n")
    val splitIdx = normalized.indexOf("\n\n")
    if (splitIdx == -1) return normalized.take(12_000)

    val headersRaw = normalized.substring(0, splitIdx)
    val bodyRaw = normalized.substring(splitIdx + 2)
    val headers = parseHeaders(headersRaw)
    val contentType = headers["content-type"].orEmpty()
    val encoding = headers["content-transfer-encoding"].orEmpty()

    val boundary = extractBoundary(contentType)
    if (boundary != null) {
      val plainParts = mutableListOf<String>()
      val htmlParts = mutableListOf<String>()
      val sections = bodyRaw.split("--$boundary")
      for (section in sections) {
        val trimmed = section.trim()
        if (trimmed.isEmpty() || trimmed == "--" || trimmed.startsWith("--")) continue
        val partSplit = trimmed.indexOf("\n\n")
        if (partSplit == -1) continue
        val partHeaders = parseHeaders(trimmed.substring(0, partSplit))
        val partBody = trimmed.substring(partSplit + 2)
        val partType = partHeaders["content-type"].orEmpty().lowercase(Locale.US)
        val partEnc = partHeaders["content-transfer-encoding"].orEmpty()

        when {
          partType.startsWith("multipart/") -> {
            val nested = extractReadableBody(trimmed)
            if (nested.isNotBlank()) plainParts += nested
          }
          partType.startsWith("text/plain") || partType.isBlank() -> {
            plainParts += decodeTransferEncoding(partBody, partEnc)
          }
          partType.startsWith("text/html") -> {
            htmlParts += decodeTransferEncoding(partBody, partEnc)
          }
        }
      }
      return when {
        plainParts.isNotEmpty() -> plainParts.joinToString("\n").take(14_000)
        htmlParts.isNotEmpty() -> htmlParts.joinToString("\n").take(14_000)
        else -> bodyRaw.take(8_000)
      }
    }

    return decodeTransferEncoding(bodyRaw, encoding).take(14_000)
  }

  internal fun decodeTransferEncoding(body: String, encoding: String): String {
    return when (encoding.trim().lowercase(Locale.US)) {
      "base64" -> runCatching {
        val clean = body.replace(Regex("\\s+"), "")
        String(Base64.getDecoder().decode(clean), StandardCharsets.UTF_8)
      }.getOrDefault(body)
      "quoted-printable" -> decodeQuotedPrintable(body)
      else -> body
    }
  }

  internal fun decodeQuotedPrintable(input: String): String {
    val unfolded = input.replace("=\n", "")
    val bytes = ByteArrayOutputStream()
    var i = 0
    while (i < unfolded.length) {
      val ch = unfolded[i]
      if (ch == '=' && i + 2 < unfolded.length) {
        val hex = unfolded.substring(i + 1, i + 3)
        val decoded = hex.toIntOrNull(16)
        if (decoded != null) {
          bytes.write(decoded)
          i += 3
          continue
        }
      }
      bytes.write(ch.code and 0xFF)
      i++
    }
    return bytes.toString(StandardCharsets.UTF_8.name())
  }

  internal fun decodeMimeWords(input: String): String {
    val mimeWordRegex = Regex("=\\?([^?]+)\\?([BQ])\\?([^?]+)\\?=", RegexOption.IGNORE_CASE)
    return mimeWordRegex.replace(input) { match ->
      val encoding = match.groupValues[2].uppercase(Locale.US)
      val payload = match.groupValues[3]
      runCatching {
        when (encoding) {
          "B" -> String(Base64.getDecoder().decode(payload), StandardCharsets.UTF_8)
          "Q" -> decodeQuotedPrintable(payload.replace('_', ' '))
          else -> match.value
        }
      }.getOrDefault(match.value)
    }
  }

  private fun extractBoundary(contentType: String): String? {
    val match = Regex("boundary=\"?([^\";\\s]+)\"?", RegexOption.IGNORE_CASE).find(contentType)
    return match?.groupValues?.get(1)
  }

  private val SCHOOL_SUBJECT_KEYWORDS = listOf(
    "homework",
    "newsletter",
    "parentvue",
    "schoology",
    "lcps",
    "rsm",
    "mathschool",
    "quiz",
    "test",
    "exam",
    "project",
    "field trip",
    "grade ",
    "elementary",
    "middle school",
    "classroom",
    "teacher",
    "parent",
    "assignment",
    "spelling",
    "concert",
    "recital",
    "practice",
  )
}
