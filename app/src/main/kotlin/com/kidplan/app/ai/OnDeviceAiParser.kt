package com.kidplan.app.ai

import com.kidplan.app.data.LcpsCalendarEvent
import com.kidplan.app.gmail.ParsedEmailResult
import com.kidplan.app.gmail.RawGmailMessage
import com.kidplan.app.gmail.SchoolEmailParser
import com.kidplan.app.model.ClassCategory
import com.kidplan.app.model.ItemPriority
import com.kidplan.app.model.KidProfile
import com.kidplan.app.model.ScheduleItem
import com.kidplan.app.model.ScheduleItemType
import com.kidplan.app.model.SyncedEmailRecord
import com.kidplan.app.model.WeeklyClass
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

@Serializable
data class AiExtractedPayload(
  val summary: String = "",
  val items: List<AiExtractedItem> = emptyList(),
  val classes: List<AiExtractedClass> = emptyList(),
)

@Serializable
data class AiExtractedItem(
  val kidName: String = "",
  val title: String = "",
  val description: String = "",
  val itemType: String = "EVENT",
  val dateIso: String = "",
  val startTime: String? = null,
  val endTime: String? = null,
  val subject: String = "",
  val priority: String = "MEDIUM",
  val studyWords: List<String> = emptyList(),
)

@Serializable
data class AiExtractedClass(
  val kidName: String = "",
  val title: String = "",
  val subject: String = "",
  val teacherOrLocation: String = "",
  val dayOfWeek: Int = 1,
  val startTime: String = "16:00",
  val endTime: String = "17:00",
  val category: String = "CLUB",
  val notes: String = "",
)

data class DailyAiBriefResult(
  val headline: String,
  val bullets: List<String>,
  val sourceLabel: String,
  val usedGeminiNano: Boolean,
)

/**
 * Pure Kotlin prompt builder, JSON decoder, and local fallback generator for KidPlan's
 * 100% On-Device AI (Gemini Nano via ML Kit GenAI Prompt API).
 */
object OnDeviceAiParser {

  private val lenientJson = Json {
    ignoreUnknownKeys = true
    isLenient = true
    coerceInputValues = true
  }

  fun buildSchoolExtractionPrompt(
    message: RawGmailMessage,
    kids: List<KidProfile>,
    referenceDate: LocalDate,
  ): String {
    val cleanBody = SchoolEmailParser.stripHtml(message.bodyText).take(2200)
    val kidsInfo = if (kids.isEmpty()) {
      "General Student"
    } else {
      kids.joinToString("; ") { "${it.name} (${it.grade}, ${it.school}, teacher ${it.homeroomTeacher})" }
    }
    val kidNameHint = if (kids.isEmpty()) {
      "Student"
    } else {
      kids.joinToString(" or ") { it.name } + " or All"
    }

    return """
      Extract school tasks, tests, homework, events, and recurring weekly classes from the message below.
      Today's reference date: $referenceDate
      Enrolled kids: $kidsInfo
      Sender: ${message.sender}
      Subject: ${message.subject}
      Message:
      $cleanBody

      Return ONLY valid JSON with this exact schema (no markdown, no explanation):
      {"summary":"one concise sentence","items":[{"kidName":"$kidNameHint","title":"short title","description":"details","itemType":"HOMEWORK|TEST|PROJECT|EVENT|ACTION_REQUIRED|TASK|BREAK","dateIso":"YYYY-MM-DD","startTime":"HH:mm or null","endTime":"HH:mm or null","subject":"subject","priority":"HIGH|MEDIUM|LOW","studyWords":[]}],"classes":[{"kidName":"$kidNameHint","title":"class title","subject":"subject","teacherOrLocation":"place","dayOfWeek":1,"startTime":"HH:mm","endTime":"HH:mm","category":"SCHOOL_CORE|RSM_MATH|RSM_ENGLISH|MUSIC|SPORTS|CLUB","notes":""}]}
    """.trimIndent()
  }

  fun parseAiExtractionJson(
    rawAiOutput: String,
    message: RawGmailMessage,
    kids: List<KidProfile>,
    referenceDate: LocalDate,
    nowEpochMs: Long = System.currentTimeMillis(),
  ): ParsedEmailResult? {
    val jsonSlice = extractJsonObject(rawAiOutput) ?: return null
    val payload = runCatching {
      lenientJson.decodeFromString<AiExtractedPayload>(jsonSlice)
    }.getOrNull() ?: return null

    val emailDate = SchoolEmailParser.parseEmailDate(message.dateHeader) ?: referenceDate
    val formattedDate = emailDate.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US))
    val cleanBody = SchoolEmailParser.stripHtml(message.bodyText)
    val defaultMatchedKids = SchoolEmailParser.matchKids(message.sender, message.subject, cleanBody, kids)
      .ifEmpty { kids }
    val linkUrl = Regex("https://[^\\s\"'<>]+")
      .find(message.bodyText)?.value

    val extractedItems = mutableListOf<ScheduleItem>()
    for ((idx, aiItem) in payload.items.withIndex()) {
      val cleanTitle = aiItem.title.trim()
      if (cleanTitle.length < 3) continue

      val validDate = parseValidIsoDate(aiItem.dateIso)
        ?: SchoolEmailParser.parseFlexibleDate(aiItem.dateIso, emailDate)
        ?: emailDate.plusDays(1)
      val targetKids = resolveTargetKids(aiItem.kidName, kids, defaultMatchedKids)
      val itemType = parseItemType(aiItem.itemType)
      val priority = parsePriority(aiItem.priority)
      val start = normalizeTime(aiItem.startTime)
      val end = normalizeTime(aiItem.endTime)

      for (kid in targetKids) {
        extractedItems += ScheduleItem(
          id = "nano_${message.id}_${kid.id}_${idx}_${cleanTitle.take(18).hashCode()}",
          kidId = kid.id,
          title = cleanTitle.take(100),
          description = aiItem.description.trim().ifBlank { "Extracted on-device from ${message.subject}" },
          itemType = itemType,
          dateIso = validDate.toString(),
          startTime = start,
          endTime = end,
          subject = aiItem.subject.trim().ifBlank { itemType.label },
          priority = priority,
          sourceEmailId = message.id,
          sourceSender = message.sender,
          sourceSubject = message.subject,
          sourceDate = formattedDate,
          externalUrl = linkUrl,
          studyWords = aiItem.studyWords.map { it.trim() }.filter { it.isNotBlank() }.distinct(),
        )
      }
    }

    val extractedClasses = mutableListOf<WeeklyClass>()
    for ((idx, aiClass) in payload.classes.withIndex()) {
      val cleanTitle = aiClass.title.trim()
      if (cleanTitle.length < 3) continue
      val targetKids = resolveTargetKids(aiClass.kidName, kids, defaultMatchedKids)
      val start = normalizeTime(aiClass.startTime) ?: "16:00"
      val end = normalizeTime(aiClass.endTime) ?: "17:00"
      val category = parseClassCategory(aiClass.category)

      for (kid in targetKids) {
        extractedClasses += WeeklyClass(
          id = "nano_cls_${message.id}_${kid.id}_$idx",
          kidId = kid.id,
          title = cleanTitle.take(90),
          subject = aiClass.subject.trim().ifBlank { category.label },
          teacherOrLocation = aiClass.teacherOrLocation.trim(),
          dayOfWeek = aiClass.dayOfWeek.coerceIn(1, 7),
          startTime = start,
          endTime = end,
          category = category,
          notes = aiClass.notes.trim().ifBlank { "Extracted by On-Device AI." },
        )
      }
    }

    val dedupedItems = extractedItems.distinctBy { "${it.kidId}|${it.dateIso}|${it.title.lowercase(Locale.US)}" }
    val matchedKidIds = (dedupedItems.map { it.kidId } + extractedClasses.map { it.kidId })
      .distinct()
      .ifEmpty { defaultMatchedKids.map { it.id } }

    val summary = payload.summary.trim().ifBlank {
      when {
        dedupedItems.isNotEmpty() -> dedupedItems.take(3).joinToString("; ") { "${it.title} (${it.dateIso})" }
        extractedClasses.isNotEmpty() -> extractedClasses.joinToString("; ") { "${it.title} (${it.startTime}-${it.endTime})" }
        else -> "Analyzed on-device — no dated tasks or classes found."
      }
    }

    val record = SyncedEmailRecord(
      id = message.id,
      sender = message.sender,
      subject = message.subject,
      date = formattedDate,
      matchedKidIds = matchedKidIds,
      extractedCount = dedupedItems.size + extractedClasses.size,
      summary = summary,
      syncedAtEpochMs = nowEpochMs,
      parserSource = "Gemini Nano (On-Device)",
    )

    return ParsedEmailResult(
      emailRecord = record,
      items = dedupedItems,
      classes = extractedClasses,
    )
  }

  /**
   * Merges Gemini Nano extraction with rule-based extraction so links, RSM tables,
   * and missed structured patterns are always preserved without duplicates.
   */
  fun mergeWithRuleFallback(
    aiResult: ParsedEmailResult,
    ruleResult: ParsedEmailResult,
  ): ParsedEmailResult {
    val seenItemKeys = aiResult.items.map { "${it.kidId}|${it.dateIso}|${it.title.lowercase(Locale.US)}" }.toMutableSet()
    val mergedItems = aiResult.items.toMutableList()
    for (ruleItem in ruleResult.items) {
      val key = "${ruleItem.kidId}|${ruleItem.dateIso}|${ruleItem.title.lowercase(Locale.US)}"
      if (seenItemKeys.add(key)) {
        mergedItems += ruleItem
      }
    }

    val seenClassKeys = aiResult.classes.map { "${it.kidId}|${it.dayOfWeek}|${it.startTime}" }.toMutableSet()
    val mergedClasses = aiResult.classes.toMutableList()
    for (ruleClass in ruleResult.classes) {
      val key = "${ruleClass.kidId}|${ruleClass.dayOfWeek}|${ruleClass.startTime}"
      if (seenClassKeys.add(key)) {
        mergedClasses += ruleClass
      }
    }

    return aiResult.copy(
      items = mergedItems,
      classes = mergedClasses,
      emailRecord = aiResult.emailRecord.copy(
        extractedCount = mergedItems.size + mergedClasses.size,
        matchedKidIds = (aiResult.emailRecord.matchedKidIds + ruleResult.emailRecord.matchedKidIds).distinct(),
      ),
    )
  }

  fun buildDailyBriefPrompt(
    selectedDate: LocalDate,
    kidLabel: String,
    itemsForDay: List<ScheduleItem>,
    classesForDay: List<WeeklyClass>,
    lcpsEvent: LcpsCalendarEvent?,
    isSummerBreak: Boolean,
  ): String {
    val dateStr = selectedDate.format(DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy", Locale.US))
    val holidayLine = when {
      lcpsEvent != null -> "LCPS Calendar: ${lcpsEvent.title} (${lcpsEvent.dayType.label})"
      isSummerBreak -> "LCPS Calendar: Summer Break (No School)"
      else -> "LCPS Calendar: Regular School Day"
    }
    val tasksBlock = if (itemsForDay.isEmpty()) {
      "None"
    } else {
      itemsForDay.take(8).joinToString("\n") { item ->
        val doneTag = if (item.isCompleted) "[DONE] " else ""
        "- $doneTag${item.itemType.label}: ${item.title} (${item.subject})"
      }
    }
    val classesBlock = if (classesForDay.isEmpty()) {
      "None"
    } else {
      classesForDay.take(6).joinToString("\n") { cls ->
        "- ${cls.startTime}-${cls.endTime}: ${cls.title}"
      }
    }

    return """
      You are a friendly, upbeat kids' school planner coach for $kidLabel.
      Date: $dateStr
      $holidayLine
      Classes:
      $classesBlock
      Due Tasks & Events:
      $tasksBlock

      Write exactly 3 short, encouraging bullet points (each starting with "- ", max 18 words each) summarizing today's priorities and 1 quick study tip. No intro or outro.
    """.trimIndent()
  }

  fun parseBulletsFromAi(rawOutput: String): List<String> {
    return rawOutput.lines()
      .map { it.trim().removePrefix("-").removePrefix("•").removePrefix("*").trim() }
      .filter { it.length >= 6 }
      .take(4)
  }

  fun buildLocalDailyBrief(
    selectedDate: LocalDate,
    kidLabel: String,
    itemsForDay: List<ScheduleItem>,
    classesForDay: List<WeeklyClass>,
    lcpsEvent: LcpsCalendarEvent?,
    isSummerBreak: Boolean,
  ): DailyAiBriefResult {
    val openTasks = itemsForDay.filter { !it.isCompleted && it.itemType != ScheduleItemType.BREAK }
    val highPriority = openTasks.filter {
      it.itemType == ScheduleItemType.TEST || it.itemType == ScheduleItemType.PROJECT || it.priority == ItemPriority.HIGH
    }
    val bullets = buildList {
      when {
        lcpsEvent?.isNoSchool == true -> add("No LCPS classes today (${lcpsEvent.title}) — great day to rest and stay ahead!")
        isSummerBreak -> add("LCPS Summer Break is on — enjoy break while keeping fun reading & math fresh!")
        lcpsEvent != null -> add("LCPS Milestone: ${lcpsEvent.title}. Regular classes are in session today.")
        classesForDay.isNotEmpty() -> add("${classesForDay.size} class(es) scheduled today, starting with ${classesForDay.first().title}.")
        else -> add("Light class day for $kidLabel — plenty of time for practice and play.")
      }

      if (highPriority.isNotEmpty()) {
        val topTitles = highPriority.take(2).joinToString(" & ") { it.title }
        add("Top priority: $topTitles — tackle this first while energy is high!")
      } else if (openTasks.isNotEmpty()) {
        add("${openTasks.size} open item(s) on the list — check them off to earn bonus stars!")
      } else {
        add("All due tasks for ${selectedDate.format(DateTimeFormatter.ofPattern("MMM d", Locale.US))} are clear — awesome job!")
      }

      val studyItem = openTasks.firstOrNull { it.studyWords.isNotEmpty() }
      if (studyItem != null) {
        add("Quick study tip: Practice ${studyItem.studyWords.take(4).joinToString(", ")} out loud for 5 minutes.")
      } else if (openTasks.any { it.itemType == ScheduleItemType.HOMEWORK }) {
        add("Study tip: Pack written homework and review online portal scores before class.")
      } else {
        add("Prep tip: Double-check backpacks and tomorrow's schedule before bedtime.")
      }
    }

    return DailyAiBriefResult(
      headline = "On-Device Plan for $kidLabel",
      bullets = bullets,
      sourceLabel = "On-Device Smart Summary",
      usedGeminiNano = false,
    )
  }

  internal fun extractJsonObject(raw: String): String? {
    val cleaned = raw
      .replace(Regex("```json\\s*", RegexOption.IGNORE_CASE), "")
      .replace("```", "")
      .trim()
    val start = cleaned.indexOf('{')
    val end = cleaned.lastIndexOf('}')
    if (start == -1 || end <= start) return null
    return cleaned.substring(start, end + 1)
  }

  private fun resolveTargetKids(
    kidNameRaw: String,
    allKids: List<KidProfile>,
    fallback: List<KidProfile>,
  ): List<KidProfile> {
    val trimmed = kidNameRaw.trim()
    if (trimmed.isBlank()) return fallback
    if (trimmed.equals("all", ignoreCase = true) || trimmed.equals("both", ignoreCase = true)) {
      return allKids
    }
    val matched = allKids.filter { kid ->
      trimmed.contains(kid.name, ignoreCase = true) || kid.name.equals(trimmed, ignoreCase = true)
    }
    return matched.ifEmpty { fallback }
  }

  private fun parseValidIsoDate(raw: String): LocalDate? {
    val trimmed = raw.trim()
    if (trimmed.length < 8) return null
    return runCatching { LocalDate.parse(trimmed.take(10)) }.getOrNull()
  }

  private fun normalizeTime(raw: String?): String? {
    if (raw.isNullOrBlank() || raw.equals("null", ignoreCase = true)) return null
    val trimmed = raw.trim()
    runCatching {
      val parsed = LocalTime.parse(trimmed)
      return "%02d:%02d".format(parsed.hour, parsed.minute)
    }
    val match = Regex("(\\d{1,2}):(\\d{2})\\s*([AP]M)?", RegexOption.IGNORE_CASE).find(trimmed) ?: return null
    var hour = match.groupValues[1].toIntOrNull() ?: return null
    val min = match.groupValues[2].toIntOrNull() ?: return null
    val ampm = match.groupValues[3].uppercase(Locale.US)
    if (ampm == "PM" && hour < 12) hour += 12
    if (ampm == "AM" && hour == 12) hour = 0
    if (hour !in 0..23 || min !in 0..59) return null
    return "%02d:%02d".format(hour, min)
  }

  private fun parseItemType(raw: String): ScheduleItemType {
    return runCatching { ScheduleItemType.valueOf(raw.trim().uppercase(Locale.US)) }
      .getOrDefault(ScheduleItemType.EVENT)
  }

  private fun parsePriority(raw: String): ItemPriority {
    return runCatching { ItemPriority.valueOf(raw.trim().uppercase(Locale.US)) }
      .getOrDefault(ItemPriority.MEDIUM)
  }

  private fun parseClassCategory(raw: String): ClassCategory {
    return runCatching { ClassCategory.valueOf(raw.trim().uppercase(Locale.US)) }
      .getOrDefault(ClassCategory.CLUB)
  }
}
