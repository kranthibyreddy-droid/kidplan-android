package com.kidplan.app.gmail

import com.kidplan.app.model.ClassCategory
import com.kidplan.app.model.ItemPriority
import com.kidplan.app.model.KidProfile
import com.kidplan.app.model.ScheduleItem
import com.kidplan.app.model.ScheduleItemType
import com.kidplan.app.model.SyncedEmailRecord
import com.kidplan.app.model.WeeklyClass
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters
import java.util.Locale

data class RawGmailMessage(
  val id: String,
  val sender: String,
  val subject: String,
  val dateHeader: String,
  val bodyText: String,
  val snippet: String = "",
)

data class ParsedEmailResult(
  val emailRecord: SyncedEmailRecord,
  val items: List<ScheduleItem>,
  val classes: List<WeeklyClass>,
)

/**
 * Rule-based offline school email & newsletter parser supporting:
 *  - Public school ParentVUE / teacher weekly letters & newsletters
 *  - After-school tutoring / math program homework notices & registration tables
 *  - General school announcements, forms, and event reminders
 */
object SchoolEmailParser {

  private val monthMap = mapOf(
    "jan" to Month.JANUARY, "january" to Month.JANUARY,
    "feb" to Month.FEBRUARY, "february" to Month.FEBRUARY,
    "mar" to Month.MARCH, "march" to Month.MARCH,
    "apr" to Month.APRIL, "april" to Month.APRIL,
    "may" to Month.MAY,
    "jun" to Month.JUNE, "june" to Month.JUNE,
    "jul" to Month.JULY, "july" to Month.JULY,
    "aug" to Month.AUGUST, "august" to Month.AUGUST,
    "sep" to Month.SEPTEMBER, "sept" to Month.SEPTEMBER, "september" to Month.SEPTEMBER,
    "oct" to Month.OCTOBER, "october" to Month.OCTOBER,
    "nov" to Month.NOVEMBER, "november" to Month.NOVEMBER,
    "dec" to Month.DECEMBER, "december" to Month.DECEMBER,
  )

  private val dayMap = mapOf(
    "mon" to DayOfWeek.MONDAY, "monday" to DayOfWeek.MONDAY,
    "tue" to DayOfWeek.TUESDAY, "tues" to DayOfWeek.TUESDAY, "tuesday" to DayOfWeek.TUESDAY,
    "wed" to DayOfWeek.WEDNESDAY, "wednesday" to DayOfWeek.WEDNESDAY,
    "thu" to DayOfWeek.THURSDAY, "thur" to DayOfWeek.THURSDAY, "thurs" to DayOfWeek.THURSDAY, "thursday" to DayOfWeek.THURSDAY,
    "fri" to DayOfWeek.FRIDAY, "friday" to DayOfWeek.FRIDAY,
    "sat" to DayOfWeek.SATURDAY, "saturday" to DayOfWeek.SATURDAY,
    "sun" to DayOfWeek.SUNDAY, "sunday" to DayOfWeek.SUNDAY,
  )

  fun stripHtml(raw: String): String {
    if (!raw.contains('<')) return normalizeWhitespace(raw)
    var text = raw
    text = text.replace(Regex("(?is)<style[^>]*>.*?</style>"), " ")
    text = text.replace(Regex("(?is)<script[^>]*>.*?</script>"), " ")
    text = text.replace(Regex("(?i)<(br|p|div|li|tr|h[1-6])[^>]*>"), "\n")
    text = text.replace(Regex("(?i)</(p|div|li|tr|h[1-6])>"), "\n")
    text = text.replace(Regex("(?i)<td[^>]*>"), " | ")
    text = text.replace(Regex("<[^>]+>"), " ")
    text = decodeHtmlEntities(text)
    return text.lines()
      .map { it.replace(Regex("[ \\t\\u00A0]+"), " ").trim() }
      .filter { it.isNotBlank() }
      .joinToString("\n")
  }

  private fun decodeHtmlEntities(input: String): String {
    return input
      .replace("&nbsp;", " ")
      .replace("&amp;", "&")
      .replace("&lt;", "<")
      .replace("&gt;", ">")
      .replace("&quot;", "\"")
      .replace("&#39;", "'")
      .replace("&#x3D;", "=")
      .replace("&rsquo;", "'")
      .replace("&lsquo;", "'")
      .replace("&rdquo;", "\"")
      .replace("&ldquo;", "\"")
      .replace("&mdash;", "—")
      .replace("&ndash;", "–")
  }

  private fun normalizeWhitespace(input: String): String {
    return input.lines()
      .map { it.replace(Regex("[ \\t]+"), " ").trim() }
      .filter { it.isNotBlank() }
      .joinToString("\n")
  }

  fun parseEmail(
    message: RawGmailMessage,
    kids: List<KidProfile>,
    nowEpochMs: Long = System.currentTimeMillis(),
    fallbackDate: LocalDate = LocalDate.now(),
  ): ParsedEmailResult {
    val cleanBody = stripHtml(message.bodyText)
    val emailDate = parseEmailDate(message.dateHeader) ?: fallbackDate
    val matchedKids = matchKids(message.sender, message.subject, cleanBody, kids)
    val targetKids = matchedKids.ifEmpty { kids }

    val extractedItems = mutableListOf<ScheduleItem>()
    val extractedClasses = mutableListOf<WeeklyClass>()

    val isRsm = message.sender.contains("mathschool.com", ignoreCase = true) ||
      message.subject.contains("RSM", ignoreCase = true)

    when {
      isRsm && message.subject.contains("RSM Homework Online", ignoreCase = true) -> {
        extractedItems += parseRsmHomework(message, cleanBody, emailDate, targetKids)
      }
      isRsm && (message.subject.contains("Registration", ignoreCase = true) ||
        cleanBody.contains("Enrolled", ignoreCase = true)) -> {
        extractedClasses += parseRsmRegistrationTable(message, cleanBody, targetKids)
      }
      else -> {
        extractedItems += parseGeneralSchoolEmail(message, cleanBody, emailDate, targetKids)
      }
    }

    val dedupedItems = extractedItems.distinctBy { "${it.kidId}|${it.dateIso}|${it.title.lowercase(Locale.US)}" }
    val summary = when {
      dedupedItems.isNotEmpty() -> dedupedItems.take(3).joinToString("; ") { "${it.title} (${it.dateIso})" }
      extractedClasses.isNotEmpty() -> extractedClasses.joinToString("; ") { "${it.title} (${it.startTime}-${it.endTime})" }
      else -> "Checked email — no dated tasks or events found."
    }

    val record = SyncedEmailRecord(
      id = message.id,
      sender = message.sender,
      subject = message.subject,
      date = emailDate.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)),
      matchedKidIds = matchedKids.map { it.id },
      extractedCount = dedupedItems.size + extractedClasses.size,
      summary = summary,
      syncedAtEpochMs = nowEpochMs,
    )

    return ParsedEmailResult(
      emailRecord = record,
      items = dedupedItems,
      classes = extractedClasses,
    )
  }

  internal fun matchKids(
    sender: String,
    subject: String,
    cleanBody: String,
    kids: List<KidProfile>,
  ): List<KidProfile> {
    val haystack = "$sender\n$subject\n${cleanBody.take(1500)}".lowercase(Locale.US)
    val matched = kids.filter { kid ->
      val nameMatch = haystack.contains(kid.name.lowercase(Locale.US))
      val teacherMatch = kid.teacherEmail.isNotBlank() && haystack.contains(kid.teacherEmail.lowercase(Locale.US))
      val sectionMatch = kid.sectionCode.isNotBlank() && haystack.contains(kid.sectionCode.lowercase(Locale.US))
      val gradeMatch = kid.grade.isNotBlank() && (
        haystack.contains(kid.grade.lowercase(Locale.US)) ||
          haystack.contains(kid.grade.lowercase(Locale.US).replace("grade ", "gr "))
        )
      val schoolKeyword = kid.school.split(" ").firstOrNull()?.lowercase(Locale.US).orEmpty()
      val schoolMatch = schoolKeyword.length >= 4 && haystack.contains(schoolKeyword)
      val schoolCode = kid.school.split(" ")
        .filter { it.isNotBlank() }
        .take(3)
        .joinToString("") { it.first().lowercase(Locale.US) }
      val codeMatch = schoolCode.length == 3 && haystack.contains("$schoolCode.noreply")
      nameMatch || teacherMatch || sectionMatch || gradeMatch || schoolMatch || codeMatch
    }
    return matched
  }

  private fun parseRsmHomework(
    message: RawGmailMessage,
    cleanBody: String,
    emailDate: LocalDate,
    targetKids: List<KidProfile>,
  ): List<ScheduleItem> {
    val items = mutableListOf<ScheduleItem>()
    val courseRegex = Regex("\\d{4}\\.[^.\\n]+\\.([^.\\n]+?)\\.?\\s+Lesson\\s+(\\d+)\\.?\\s*Homework", RegexOption.IGNORE_CASE)
    val subjectMatch = courseRegex.find(message.subject)
    val courseRaw = subjectMatch?.groupValues?.get(1)?.trim() ?: "Math Class"
    val lessonNum = subjectMatch?.groupValues?.get(2)?.toIntOrNull()

    val isEnglish = courseRaw.contains("English", ignoreCase = true)
    val subjectLabel = if (isEnglish) "English Program" else "Math Program"
    val classDay = detectDayOfWeek(courseRaw) ?: DayOfWeek.SATURDAY
    val dueDate = emailDate.with(TemporalAdjusters.next(classDay))

    val isCompletedNotice = cleanBody.contains("has just completed his homework", ignoreCase = true) ||
      cleanBody.contains("has just completed her homework", ignoreCase = true) ||
      cleanBody.contains("Homework completed", ignoreCase = true)

    val scoreMatch = Regex("score of (\\d+)", RegexOption.IGNORE_CASE).find(cleanBody)
    val portalUrl = Regex("https://[^\\s\"'<>]+").find(message.bodyText)?.value

    for (kid in targetKids) {
      if (isCompletedNotice) {
        val scoreNote = scoreMatch?.let { "Completed with score ${it.groupValues[1]}!" } ?: "Completed online!"
        items += ScheduleItem(
          id = "gmail_${message.id}_${kid.id}_done",
          kidId = kid.id,
          title = "RSM $courseRaw — Lesson ${lessonNum ?: ""} Homework".replace("  ", " ").trim(),
          description = scoreNote,
          itemType = ScheduleItemType.HOMEWORK,
          dateIso = emailDate.toString(),
          subject = subjectLabel,
          isCompleted = true,
          priority = ItemPriority.LOW,
          sourceEmailId = message.id,
          sourceSender = message.sender,
          sourceSubject = message.subject,
          sourceDate = emailDate.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)),
          externalUrl = portalUrl,
        )
      } else {
        // Check if previous week's assignment was Not Submitted
        if (cleanBody.contains("Not Submitted", ignoreCase = true) && lessonNum != null && lessonNum > 1) {
          items += ScheduleItem(
            id = "gmail_${message.id}_${kid.id}_missing_prev",
            kidId = kid.id,
            title = "Catch Up: RSM $courseRaw — Lesson ${lessonNum - 1} HW",
            description = "Previous week's homework was marked Not Submitted. Complete online & written solutions.",
            itemType = ScheduleItemType.HOMEWORK,
            dateIso = dueDate.toString(),
            subject = subjectLabel,
            priority = ItemPriority.HIGH,
            sourceEmailId = message.id,
            sourceSender = message.sender,
            sourceSubject = message.subject,
            sourceDate = emailDate.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)),
            externalUrl = portalUrl,
          )
        }

        items += ScheduleItem(
          id = "gmail_${message.id}_${kid.id}_current",
          kidId = kid.id,
          title = "RSM $courseRaw — Lesson ${lessonNum ?: "Weekly"} Homework",
          description = "Weekly assigned RSM homework (online score + written paper solutions).",
          itemType = ScheduleItemType.HOMEWORK,
          dateIso = dueDate.toString(),
          subject = subjectLabel,
          priority = ItemPriority.HIGH,
          sourceEmailId = message.id,
          sourceSender = message.sender,
          sourceSubject = message.subject,
          sourceDate = emailDate.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)),
          externalUrl = portalUrl,
        )
      }
    }
    return items
  }

  private fun parseRsmRegistrationTable(
    message: RawGmailMessage,
    cleanBody: String,
    targetKids: List<KidProfile>,
  ): List<WeeklyClass> {
    val classes = mutableListOf<WeeklyClass>()
    val rowRegex = Regex(
      "([A-Za-z0-9_ ]+?)\\s*\\|\\s*Enrolled\\s*\\|\\s*(Monday|Tuesday|Wednesday|Thursday|Friday|Saturday|Sunday)\\s*\\|\\s*(\\d{1,2}:\\d{2}\\s*[AP]M)\\s*-\\s*(\\d{1,2}:\\d{2}\\s*[AP]M)",
      RegexOption.IGNORE_CASE,
    )
    for (match in rowRegex.findAll(cleanBody)) {
      val className = match.groupValues[1].trim()
      val dayName = match.groupValues[2].lowercase(Locale.US)
      val dayOfWeek = dayMap[dayName]?.value ?: continue
      val start24 = to24HourTime(match.groupValues[3]) ?: "18:00"
      val end24 = to24HourTime(match.groupValues[4]) ?: "20:00"
      val isEnglish = className.contains("English", ignoreCase = true)

      for (kid in targetKids) {
        classes += WeeklyClass(
          id = "gmail_cls_${kid.id}_${className.replace(" ", "_").lowercase(Locale.US)}",
          kidId = kid.id,
          title = "RSM ${if (isEnglish) "English" else "Math"} ($className)",
          subject = if (isEnglish) "English" else "Mathematics",
          teacherOrLocation = "Learning Center",
          dayOfWeek = dayOfWeek,
          startTime = start24,
          endTime = end24,
          category = if (isEnglish) ClassCategory.RSM_ENGLISH else ClassCategory.RSM_MATH,
          notes = "Auto-imported from RSM registration email.",
        )
      }
    }
    return classes
  }

  private fun parseGeneralSchoolEmail(
    message: RawGmailMessage,
    cleanBody: String,
    emailDate: LocalDate,
    targetKids: List<KidProfile>,
  ): List<ScheduleItem> {
    val items = mutableListOf<ScheduleItem>()
    val formattedEmailDate = emailDate.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US))
    val linkUrl = Regex("https://[^\\s\"'<>]+")
      .find(message.bodyText)?.value

    // 1. Check Parent Action / Google Form required emails
    if (message.subject.contains("Parent Response Needed", ignoreCase = true) ||
      cleanBody.contains("complete the Google Form", ignoreCase = true)
    ) {
      val title = message.subject.substringAfterLast(" - ").trim().ifBlank { "Parent Form Response Needed" }
      for (kid in targetKids) {
        items += ScheduleItem(
          id = "gmail_${message.id}_${kid.id}_action",
          kidId = kid.id,
          title = title,
          description = cleanBody.lines().firstOrNull { it.length > 35 }?.take(220) ?: message.subject,
          itemType = ScheduleItemType.ACTION_REQUIRED,
          dateIso = emailDate.plusDays(1).toString(),
          subject = extractSubjectContext(message.subject),
          priority = ItemPriority.HIGH,
          sourceEmailId = message.id,
          sourceSender = message.sender,
          sourceSubject = message.subject,
          sourceDate = formattedEmailDate,
          externalUrl = linkUrl,
        )
      }
    }

    // 2. Structured "Date: Tuesday, December 1, 2026" + "Time: 6:30–7:30 PM" event blocks
    val explicitDateMatch = Regex(
      "Date:\\s*(?:[A-Za-z]+,\\s*)?([A-Za-z]+)\\s+(\\d{1,2})(?:st|nd|rd|th)?(?:,\\s*(\\d{4}))?",
      RegexOption.IGNORE_CASE,
    ).find(cleanBody)
    if (explicitDateMatch != null) {
      val parsedDate = resolveMonthDay(
        explicitDateMatch.groupValues[1],
        explicitDateMatch.groupValues[2].toIntOrNull() ?: 1,
        explicitDateMatch.groupValues[3].toIntOrNull(),
        emailDate,
      )
      if (parsedDate != null) {
        val timeRange = extractTimeRange(cleanBody)
        val cleanTitle = message.subject
          .replace(Regex("^\\[[^]]+]\\s*"), "")
          .substringBefore("—")
          .trim()
          .ifBlank { message.subject }
        for (kid in targetKids) {
          items += ScheduleItem(
            id = "gmail_${message.id}_${kid.id}_event_${parsedDate}",
            kidId = kid.id,
            title = cleanTitle,
            description = cleanBody.take(260),
            itemType = ScheduleItemType.EVENT,
            dateIso = parsedDate.toString(),
            startTime = timeRange?.first,
            endTime = timeRange?.second,
            subject = extractSubjectContext(message.subject),
            priority = ItemPriority.MEDIUM,
            sourceEmailId = message.id,
            sourceSender = message.sender,
            sourceSubject = message.subject,
            sourceDate = formattedEmailDate,
            externalUrl = linkUrl,
          )
        }
      }
    }

    // 3. Date-prefixed lines (e.g., "Tuesday, November 24th: Persuasive Essay Due",
    //    "November 30: Orders must be submitted...", "Tues, 11/24: Natural Disasters Essay Due")
    val datedLineRegex = Regex(
      "(?:(?:Mon|Tue|Tues|Wed|Thu|Thur|Thurs|Fri|Sat|Sun|Monday|Tuesday|Wednesday|Thursday|Friday|Saturday|Sunday)[.,]?\\s+)?((?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)[a-z]*\\.?\\s+\\d{1,2}(?:st|nd|rd|th)?|\\d{1,2}/\\d{1,2})\\s*[:\\-–]\\s*([^\\n]{6,140})",
      RegexOption.IGNORE_CASE,
    )
    for (match in datedLineRegex.findAll(cleanBody)) {
      val dateToken = match.groupValues[1]
      val label = match.groupValues[2].trim().trimEnd('.')
      if (label.length < 5 || label.startsWith("http", ignoreCase = true)) continue
      val resolvedDate = parseFlexibleDate(dateToken, emailDate) ?: continue
      val type = classifyItemType(label)
      val timeRange = extractTimeRange(label)
      for (kid in targetKids) {
        items += ScheduleItem(
          id = "gmail_${message.id}_${kid.id}_${resolvedDate}_${label.take(24).hashCode()}",
          kidId = kid.id,
          title = label.take(90),
          description = "Extracted from ${message.subject}",
          itemType = type,
          dateIso = resolvedDate.toString(),
          startTime = timeRange?.first,
          endTime = timeRange?.second,
          subject = extractSubjectContext(message.subject),
          priority = if (type == ScheduleItemType.TEST || type == ScheduleItemType.PROJECT) ItemPriority.HIGH else ItemPriority.MEDIUM,
          sourceEmailId = message.id,
          sourceSender = message.sender,
          sourceSubject = message.subject,
          sourceDate = formattedEmailDate,
          externalUrl = linkUrl,
        )
      }
    }

    // 4. Inline "Tentative Test Date: 12/10" or "due Tuesday, November 24th"
    val inlineTestRegex = Regex(
      "(Tentative\\s+Test\\s+Date|Test\\s+Date|Assessment|Quiz)\\s*[:\\-]?\\s*(?:[A-Za-z]+,?\\s*)?(\\d{1,2}/\\d{1,2}|(?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)[a-z]*\\.?\\s+\\d{1,2}(?:st|nd|rd|th)?)",
      RegexOption.IGNORE_CASE,
    )
    for (match in inlineTestRegex.findAll(cleanBody)) {
      val resolvedDate = parseFlexibleDate(match.groupValues[2], emailDate) ?: continue
      val surroundingStart = (match.range.first - 60).coerceAtLeast(0)
      val contextSnippet = cleanBody.substring(surroundingStart, match.range.last + 1).replace("\n", " ").trim()
      val title = if (contextSnippet.contains("Science", ignoreCase = true)) {
        "Science Test (${match.groupValues[2]})"
      } else if (contextSnippet.contains("Math", ignoreCase = true)) {
        "Math Test (${match.groupValues[2]})"
      } else {
        "${match.groupValues[1].trim()} (${match.groupValues[2]})"
      }
      for (kid in targetKids) {
        items += ScheduleItem(
          id = "gmail_${message.id}_${kid.id}_inline_${resolvedDate}_${title.hashCode()}",
          kidId = kid.id,
          title = title,
          description = contextSnippet.take(200),
          itemType = ScheduleItemType.TEST,
          dateIso = resolvedDate.toString(),
          subject = extractSubjectContext(message.subject),
          priority = ItemPriority.HIGH,
          sourceEmailId = message.id,
          sourceSender = message.sender,
          sourceSubject = message.subject,
          sourceDate = formattedEmailDate,
        )
      }
    }

    // 5. Natural English sentences where the event/task comes BEFORE the date
    //    (e.g., "Science Test on Thursday, December 17", "Math project due 12/15", "Winter Concert - Dec 18 at 6:00 PM")
    val naturalDateRegex = Regex(
      "\\b((?:Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)[a-z]*\\.?\\s+\\d{1,2}(?:st|nd|rd|th)?(?:,?\\s*\\d{4})?|\\d{1,2}/\\d{1,2}(?:/\\d{2,4})?)\\b",
      RegexOption.IGNORE_CASE,
    )
    val actionableKeywordRegex = Regex(
      "\\b(test|quiz|exam|assessment|homework|hw|assignment|project|essay|poster|due|deadline|concert|recital|field\\s+trip|picture\\s+day|celebration|party|conference|form|permission|order|rsvp|night|drive|practice|game|early\\s+release|no\\s+school|holiday|break|report\\s+card|spirit\\s+day)\\b",
      RegexOption.IGNORE_CASE,
    )
    for (rawLine in cleanBody.lines()) {
      val line = rawLine.trim().trimStart('•', '-', '*')
      if (line.length < 10 || line.length > 220) continue
      if (line.startsWith("http", ignoreCase = true) || line.startsWith("Date:", ignoreCase = true)) continue
      if (!actionableKeywordRegex.containsMatchIn(line)) continue

      val dateMatch = naturalDateRegex.find(line) ?: continue
      val resolvedDate = parseFlexibleDate(dateMatch.groupValues[1], emailDate) ?: continue
      // Skip dates wildly outside the school year window (> 180 days away)
      if (kotlin.math.abs(java.time.temporal.ChronoUnit.DAYS.between(emailDate, resolvedDate)) > 180) continue

      val type = classifyItemType(line)
      val timeRange = extractTimeRange(line)
      val cleanTitle = line
        .replace(Regex("\\s+"), " ")
        .trim()
        .trimEnd('.', ':', ';')
        .take(90)

      for (kid in targetKids) {
        val alreadyExtractedForDate = items.any {
          it.kidId == kid.id && it.dateIso == resolvedDate.toString() &&
            (it.title.contains(cleanTitle.take(20), ignoreCase = true) || cleanTitle.contains(it.title.take(20), ignoreCase = true))
        }
        if (alreadyExtractedForDate) continue

        items += ScheduleItem(
          id = "gmail_${message.id}_${kid.id}_nat_${resolvedDate}_${cleanTitle.take(24).hashCode()}",
          kidId = kid.id,
          title = cleanTitle,
          description = "Extracted from ${message.subject}",
          itemType = type,
          dateIso = resolvedDate.toString(),
          startTime = timeRange?.first,
          endTime = timeRange?.second,
          subject = extractSubjectContext("${message.subject} $line"),
          priority = if (type == ScheduleItemType.TEST || type == ScheduleItemType.PROJECT) ItemPriority.HIGH else ItemPriority.MEDIUM,
          sourceEmailId = message.id,
          sourceSender = message.sender,
          sourceSubject = message.subject,
          sourceDate = formattedEmailDate,
          externalUrl = linkUrl,
        )
      }
    }

    // 6. Relative "tomorrow" reminders (e.g., "tomorrow we are collecting shoes", "Tomorrow we will have pie!")
    if (items.isEmpty() && cleanBody.contains("tomorrow", ignoreCase = true)) {
      val tomorrowDate = emailDate.plusDays(1)
      val title = message.subject.substringAfterLast(" - ").trim().ifBlank { message.subject }
      val timeRange = extractTimeRange(cleanBody)
      for (kid in targetKids) {
        items += ScheduleItem(
          id = "gmail_${message.id}_${kid.id}_tomorrow",
          kidId = kid.id,
          title = title,
          description = cleanBody.take(240),
          itemType = classifyItemType("$title $cleanBody"),
          dateIso = tomorrowDate.toString(),
          startTime = timeRange?.first,
          endTime = timeRange?.second,
          subject = extractSubjectContext(message.subject),
          priority = ItemPriority.MEDIUM,
          sourceEmailId = message.id,
          sourceSender = message.sender,
          sourceSubject = message.subject,
          sourceDate = formattedEmailDate,
          externalUrl = linkUrl,
        )
      }
    }

    // 7. Subject-level dated event fallback (e.g., Subject: "Winter Concert - Dec 18" or "Math Quiz 12/15")
    if (items.isEmpty()) {
      val subjectDateMatch = naturalDateRegex.find(message.subject)
      if (subjectDateMatch != null && actionableKeywordRegex.containsMatchIn("${message.subject} ${cleanBody.take(400)}")) {
        val resolvedDate = parseFlexibleDate(subjectDateMatch.groupValues[1], emailDate)
        if (resolvedDate != null) {
          val cleanTitle = message.subject.replace(Regex("^\\[[^]]+]\\s*"), "").trim().take(90)
          val type = classifyItemType("$cleanTitle ${cleanBody.take(300)}")
          val timeRange = extractTimeRange(cleanBody.take(600))
          for (kid in targetKids) {
            items += ScheduleItem(
              id = "gmail_${message.id}_${kid.id}_subj_${resolvedDate}",
              kidId = kid.id,
              title = cleanTitle,
              description = cleanBody.take(240),
              itemType = type,
              dateIso = resolvedDate.toString(),
              startTime = timeRange?.first,
              endTime = timeRange?.second,
              subject = extractSubjectContext(message.subject),
              priority = if (type == ScheduleItemType.TEST || type == ScheduleItemType.PROJECT) ItemPriority.HIGH else ItemPriority.MEDIUM,
              sourceEmailId = message.id,
              sourceSender = message.sender,
              sourceSubject = message.subject,
              sourceDate = formattedEmailDate,
              externalUrl = linkUrl,
            )
          }
        }
      }
    }

    return items
  }

  private fun classifyItemType(text: String): ScheduleItemType {
    val lower = text.lowercase(Locale.US)
    return when {
      lower.contains("no school") || lower.contains("break") || lower.contains("holiday") -> ScheduleItemType.BREAK
      lower.contains("test") || lower.contains("assessment") || lower.contains("quiz") -> ScheduleItemType.TEST
      lower.contains("project") || lower.contains("essay") || lower.contains("poster") -> ScheduleItemType.PROJECT
      lower.contains("homework") || lower.contains(" hw") -> ScheduleItemType.HOMEWORK
      lower.contains("order") || lower.contains("form") || lower.contains("rsvp") || lower.contains("permission") || lower.contains("response needed") -> ScheduleItemType.ACTION_REQUIRED
      else -> ScheduleItemType.EVENT
    }
  }

  private fun extractSubjectContext(subject: String): String {
    val lower = subject.lowercase(Locale.US)
    return when {
      lower.contains("art") -> "Art"
      lower.contains("reading") -> "Reading & ELA"
      lower.contains("math") -> "Math"
      lower.contains("rsm") -> "Math Program"
      lower.contains("shoe drive") -> "School Community"
      lower.contains("newsletter") -> "School Newsletter"
      else -> "School Update"
    }
  }

  internal fun parseEmailDate(dateHeader: String): LocalDate? {
    if (dateHeader.isBlank()) return null
    val cleaned = dateHeader.replace(Regex("\\s*\\([^)]*\\)\\s*$"), "").trim()
    val formatters = listOf(
      DateTimeFormatter.RFC_1123_DATE_TIME,
      DateTimeFormatter.ofPattern("d MMM yyyy HH:mm:ss Z", Locale.US),
      DateTimeFormatter.ofPattern("EEE, d MMM yyyy HH:mm:ss Z", Locale.US),
      DateTimeFormatter.ofPattern("EEE, d MMM yyyy HH:mm:ss z", Locale.US),
    )
    for (formatter in formatters) {
      runCatching { return ZonedDateTime.parse(cleaned, formatter).toLocalDate() }
    }
    return null
  }

  internal fun parseFlexibleDate(token: String, referenceDate: LocalDate): LocalDate? {
    val trimmed = token.trim()
    val slashMatch = Regex("^(\\d{1,2})/(\\d{1,2})(?:/(\\d{2,4}))?$").find(trimmed)
    if (slashMatch != null) {
      val month = slashMatch.groupValues[1].toIntOrNull() ?: return null
      val day = slashMatch.groupValues[2].toIntOrNull() ?: return null
      val yearRaw = slashMatch.groupValues[3].toIntOrNull()
      val year = when {
        yearRaw == null -> inferYear(month, referenceDate)
        yearRaw < 100 -> 2000 + yearRaw
        else -> yearRaw
      }
      return runCatching { LocalDate.of(year, month, day) }.getOrNull()
    }

    val wordMatch = Regex("^([A-Za-z]+)\\.?\\s+(\\d{1,2})(?:st|nd|rd|th)?(?:,?\\s*(\\d{4}))?$").find(trimmed)
    if (wordMatch != null) {
      return resolveMonthDay(
        wordMatch.groupValues[1],
        wordMatch.groupValues[2].toIntOrNull() ?: return null,
        wordMatch.groupValues[3].toIntOrNull(),
        referenceDate,
      )
    }
    return null
  }

  private fun resolveMonthDay(
    monthWord: String,
    day: Int,
    explicitYear: Int?,
    referenceDate: LocalDate,
  ): LocalDate? {
    val month = monthMap[monthWord.lowercase(Locale.US).trimEnd('.')] ?: return null
    val year = explicitYear ?: inferYear(month.value, referenceDate)
    return runCatching { LocalDate.of(year, month, day) }.getOrNull()
  }

  private fun inferYear(month: Int, referenceDate: LocalDate): Int {
    return when {
      referenceDate.monthValue >= 10 && month <= 3 -> referenceDate.year + 1
      referenceDate.monthValue <= 2 && month >= 10 -> referenceDate.year - 1
      else -> referenceDate.year
    }
  }

  private fun detectDayOfWeek(text: String): DayOfWeek? {
    val tokens = text.lowercase(Locale.US).split(Regex("[^a-z]+"))
    for (token in tokens) {
      dayMap[token]?.let { return it }
    }
    return null
  }

  internal fun extractTimeRange(text: String): Pair<String, String>? {
    val amPmRange = Regex("(\\d{1,2}:\\d{2})\\s*([AP]M)?\\s*(?:-|–|to)\\s*(\\d{1,2}:\\d{2})\\s*([AP]M)", RegexOption.IGNORE_CASE)
      .find(text)
    if (amPmRange != null) {
      val endAmPm = amPmRange.groupValues[4].uppercase(Locale.US)
      val startAmPm = amPmRange.groupValues[2].ifBlank { endAmPm }.uppercase(Locale.US)
      val s = to24HourTime("${amPmRange.groupValues[1]} $startAmPm")
      val e = to24HourTime("${amPmRange.groupValues[3]} $endAmPm")
      if (s != null && e != null) return s to e
    }
    val bareRange = Regex("\\b(\\d{1,2}:\\d{2})\\s*(?:-|–)\\s*(\\d{1,2}:\\d{2})\\b").find(text)
    if (bareRange != null) {
      val s = padHour(bareRange.groupValues[1])
      val e = padHour(bareRange.groupValues[2])
      return s to e
    }
    return null
  }

  private fun padHour(hhmm: String): String {
    val parts = hhmm.split(":")
    if (parts.size != 2) return hhmm
    return "%02d:%02d".format(parts[0].toIntOrNull() ?: 0, parts[1].toIntOrNull() ?: 0)
  }

  private fun to24HourTime(raw: String): String? {
    val match = Regex("(\\d{1,2}):(\\d{2})\\s*([AP]M)", RegexOption.IGNORE_CASE).find(raw.trim()) ?: return null
    var hour = match.groupValues[1].toIntOrNull() ?: return null
    val minute = match.groupValues[2].toIntOrNull() ?: return null
    val period = match.groupValues[3].uppercase(Locale.US)
    if (period == "PM" && hour < 12) hour += 12
    if (period == "AM" && hour == 12) hour = 0
    return "%02d:%02d".format(hour, minute)
  }
}
