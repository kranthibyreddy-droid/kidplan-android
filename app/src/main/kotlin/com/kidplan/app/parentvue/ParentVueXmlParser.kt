package com.kidplan.app.parentvue

import com.kidplan.app.gmail.RawGmailMessage
import com.kidplan.app.model.ClassCategory
import com.kidplan.app.model.ItemPriority
import com.kidplan.app.model.ScheduleItem
import com.kidplan.app.model.ScheduleItemType
import com.kidplan.app.model.WeeklyClass
import org.w3c.dom.Document
import org.w3c.dom.Element
import org.w3c.dom.Node
import org.xml.sax.InputSource
import java.io.StringReader
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

data class ParentVueChild(
  val childIntId: String,
  val fullName: String,
  val firstName: String,
  val grade: String,
  val schoolName: String,
  val orgYearGu: String = "",
)

data class ParentVueCourseClass(
  val period: String,
  val courseTitle: String,
  val roomName: String,
  val teacherName: String,
  val teacherEmail: String,
  val startTime24: String?,
  val endTime24: String?,
  val sectionMark: String = "",
)

data class ParentVueAssignment(
  val id: String,
  val courseTitle: String,
  val teacherName: String,
  val measureTitle: String,
  val assignmentType: String,
  val dueDateIso: String,
  val score: String,
  val points: String,
  val notes: String,
  val isMissing: Boolean,
  val isGraded: Boolean,
)

data class ParentVueCalendarEvent(
  val id: String,
  val title: String,
  val dateIso: String,
  val startTime24: String?,
  val dayType: String,
  val description: String,
  val isNoSchool: Boolean,
)

/**
 * Pure-JVM XML builder & parser for Edupoint Synergy ParentVUE SOAP web services
 * (`https://portal.lcps.org/Service/PXPCommunication.asmx`).
 */
object ParentVueXmlParser {

  private val usDateFormats = listOf(
    DateTimeFormatter.ofPattern("M/d/yyyy", Locale.US),
    DateTimeFormatter.ofPattern("MM/dd/yyyy", Locale.US),
    DateTimeFormatter.ofPattern("M/d/yyyy h:mm:ss a", Locale.US),
    DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US),
    DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US),
  )

  private val time12Formats = listOf(
    DateTimeFormatter.ofPattern("h:mm a", Locale.US),
    DateTimeFormatter.ofPattern("hh:mm a", Locale.US),
    DateTimeFormatter.ofPattern("h:mm:ss a", Locale.US),
    DateTimeFormatter.ofPattern("H:mm", Locale.US),
    DateTimeFormatter.ofPattern("HH:mm", Locale.US),
  )

  fun normalizeServiceUrl(portalUrl: String): String {
    val clean = portalUrl.trim().trimEnd('/')
    if (clean.isBlank()) return "https://portal.lcps.org/Service/PXPCommunication.asmx"
    val withScheme = if (clean.startsWith("http://", ignoreCase = true) || clean.startsWith("https://", ignoreCase = true)) {
      clean
    } else {
      "https://$clean"
    }
    return if (withScheme.endsWith("PXPCommunication.asmx", ignoreCase = true)) {
      withScheme
    } else {
      "$withScheme/Service/PXPCommunication.asmx"
    }
  }

  fun buildSoapEnvelope(
    username: String,
    password: String,
    methodName: String,
    paramXml: String = "<Parms></Parms>",
    isParent: Boolean = true,
  ): String {
    val parentFlag = if (isParent) "1" else "0"
    return """<?xml version="1.0" encoding="utf-8"?>
<soap:Envelope xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xmlns:xsd="http://www.w3.org/2001/XMLSchema" xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/">
  <soap:Body>
    <ProcessWebServiceRequest xmlns="http://edupoint.com/webservices/">
      <userID>${escapeXml(username.trim())}</userID>
      <password>${escapeXml(password)}</password>
      <skipLoginLog>1</skipLoginLog>
      <parent>$parentFlag</parent>
      <webServiceHandleName>PXPWebServices</webServiceHandleName>
      <methodName>${escapeXml(methodName)}</methodName>
      <paramStr>${escapeXml(paramXml)}</paramStr>
    </ProcessWebServiceRequest>
  </soap:Body>
</soap:Envelope>"""
  }

  fun buildChildParamXml(
    childIntId: String,
    extraElements: Map<String, String> = emptyMap(),
  ): String {
    return buildString {
      append("<Parms>")
      append("<ChildIntID>").append(escapeXml(childIntId)).append("</ChildIntID>")
      extraElements.forEach { (k, v) ->
        append("<").append(k).append(">").append(escapeXml(v)).append("</").append(k).append(">")
      }
      append("</Parms>")
    }
  }

  /**
   * Unwraps `<ProcessWebServiceRequestResult>` from the outer SOAP response XML.
   */
  fun extractSoapResultXml(soapResponseXml: String): String {
    val doc = parseXmlDocument(soapResponseXml)
    val faultNodes = doc.getElementsByTagName("faultstring")
    if (faultNodes.length > 0) {
      val fault = faultNodes.item(0)?.textContent?.trim().orEmpty()
      if (fault.isNotBlank()) throw IllegalStateException("ParentVUE SOAP fault: $fault")
    }

    val resultNodes = doc.getElementsByTagName("ProcessWebServiceRequestResult")
    if (resultNodes.length == 0) {
      val localMatch = findFirstElementByLocalName(doc.documentElement, "ProcessWebServiceRequestResult")
      if (localMatch != null) return localMatch.textContent.orEmpty().trim()
      throw IllegalStateException("Unexpected ParentVUE response (missing ProcessWebServiceRequestResult).")
    }
    return resultNodes.item(0)?.textContent.orEmpty().trim()
  }

  /**
   * Returns a human-readable error message if Synergy returned `<RT_ERROR .../>`, or null if healthy.
   */
  fun extractSynergyError(innerXml: String): String? {
    if (innerXml.isBlank()) return "Empty response from ParentVUE."
    val doc = runCatching { parseXmlDocument(innerXml) }.getOrNull() ?: return null
    val root = doc.documentElement ?: return null
    if (root.tagName.equals("RT_ERROR", ignoreCase = true)) {
      return root.getAttribute("ERROR_MESSAGE").ifBlank {
        root.getAttribute("ErrorMessage").ifBlank {
          root.textContent?.trim().orEmpty().ifBlank { "ParentVUE returned an authentication or server error." }
        }
      }
    }
    val rtError = findFirstElementByLocalName(root, "RT_ERROR")
    if (rtError != null) {
      return rtError.getAttribute("ERROR_MESSAGE").ifBlank {
        rtError.getAttribute("ErrorMessage").ifBlank { "ParentVUE returned an error." }
      }
    }
    return null
  }

  fun parseChildList(innerXml: String): List<ParentVueChild> {
    extractSynergyError(innerXml)?.let { throw IllegalStateException(it) }
    val doc = parseXmlDocument(innerXml)
    val childElements = findElementsByLocalName(doc.documentElement, "Child")
    return childElements.mapIndexedNotNull { idx, el ->
      val intId = attrOrChildText(el, "ChildIntID").ifBlank { idx.toString() }
      val fullName = attrOrChildText(el, "ChildName")
        .ifBlank { attrOrChildText(el, "Name") }
        .trim()
      if (fullName.isBlank()) return@mapIndexedNotNull null
      val firstName = extractFirstName(fullName)
      val rawGrade = attrOrChildText(el, "Grade").trim()
      val formattedGrade = when {
        rawGrade.isBlank() -> ""
        rawGrade.startsWith("Grade", ignoreCase = true) -> rawGrade
        rawGrade.equals("K", ignoreCase = true) || rawGrade.equals("KG", ignoreCase = true) -> "Kindergarten"
        rawGrade.all { it.isDigit() } -> "Grade $rawGrade"
        else -> rawGrade
      }
      val school = attrOrChildText(el, "OrganizationName")
        .ifBlank { attrOrChildText(el, "SchoolName") }
        .trim()
      val orgYearGu = attrOrChildText(el, "OrgYearGU").trim()
      ParentVueChild(
        childIntId = intId,
        fullName = fullName,
        firstName = firstName,
        grade = formattedGrade,
        schoolName = school,
        orgYearGu = orgYearGu,
      )
    }
  }

  fun parseClassSchedule(innerXml: String): List<ParentVueCourseClass> {
    extractSynergyError(innerXml)?.let { throw IllegalStateException(it) }
    val doc = parseXmlDocument(innerXml)

    // Prefer TodayScheduleInfoData -> ClassInfo when start/end times are present
    val classInfoByPeriodOrName = mutableMapOf<String, Pair<String?, String?>>()
    val classInfoNodes = findElementsByLocalName(doc.documentElement, "ClassInfo")
    for (el in classInfoNodes) {
      val name = attrOrChildText(el, "ClassName").trim()
      val period = attrOrChildText(el, "Period").trim()
      val start = parseTime24(attrOrChildText(el, "StartTime"))
      val end = parseTime24(attrOrChildText(el, "EndTime"))
      if (start != null && end != null) {
        if (period.isNotBlank()) classInfoByPeriodOrName["p:$period"] = start to end
        if (name.isNotBlank()) classInfoByPeriodOrName["n:${name.lowercase(Locale.US)}"] = start to end
      }
    }

    val results = mutableListOf<ParentVueCourseClass>()
    val listings = findElementsByLocalName(doc.documentElement, "ClassListing")
    for (el in listings) {
      val title = attrOrChildText(el, "CourseTitle").trim()
      if (title.isBlank()) continue
      val period = attrOrChildText(el, "Period").trim()
      val room = attrOrChildText(el, "RoomName").trim()
      val teacher = attrOrChildText(el, "Teacher").trim()
      val email = attrOrChildText(el, "TeacherEmail").trim()
      val sectionMark = attrOrChildText(el, "SectionGU").ifBlank { attrOrChildText(el, "SectionID") }.trim()
      val times = classInfoByPeriodOrName["p:$period"]
        ?: classInfoByPeriodOrName["n:${title.lowercase(Locale.US)}"]
      results += ParentVueCourseClass(
        period = period,
        courseTitle = title,
        roomName = room,
        teacherName = teacher,
        teacherEmail = email,
        startTime24 = times?.first,
        endTime24 = times?.second,
        sectionMark = sectionMark,
      )
    }

    // Fallback: if ClassListing was empty, read ClassInfo directly
    if (results.isEmpty()) {
      for (el in classInfoNodes) {
        val title = attrOrChildText(el, "ClassName").trim()
        if (title.isBlank()) continue
        results += ParentVueCourseClass(
          period = attrOrChildText(el, "Period").trim(),
          courseTitle = title,
          roomName = attrOrChildText(el, "RoomName").trim(),
          teacherName = attrOrChildText(el, "TeacherName").trim(),
          teacherEmail = attrOrChildText(el, "TeacherEmail").trim(),
          startTime24 = parseTime24(attrOrChildText(el, "StartTime")),
          endTime24 = parseTime24(attrOrChildText(el, "EndTime")),
        )
      }
    }

    return results.distinctBy { "${it.period}|${it.courseTitle.lowercase(Locale.US)}" }
  }

  fun parseGradebookAssignments(innerXml: String): List<ParentVueAssignment> {
    extractSynergyError(innerXml)?.let { throw IllegalStateException(it) }
    val doc = parseXmlDocument(innerXml)
    val assignments = mutableListOf<ParentVueAssignment>()

    val courses = findElementsByLocalName(doc.documentElement, "Course")
    for (courseEl in courses) {
      val courseTitle = attrOrChildText(courseEl, "Title").trim().ifBlank { "School Class" }
      val teacher = attrOrChildText(courseEl, "Staff").trim()
      val assignmentNodes = findElementsByLocalName(courseEl, "Assignment")
      for (asgnEl in assignmentNodes) {
        val measure = attrOrChildText(asgnEl, "Measure").trim()
        if (measure.isBlank()) continue
        val dueRaw = attrOrChildText(asgnEl, "DueDate").ifBlank { attrOrChildText(asgnEl, "Date") }
        val dueDateIso = parseDateIso(dueRaw) ?: continue
        val gbId = attrOrChildText(asgnEl, "GradebookID").ifBlank { "${courseTitle}_${measure}_$dueDateIso".hashCode().toString() }
        val type = attrOrChildText(asgnEl, "Type").trim()
        val score = attrOrChildText(asgnEl, "Score").trim()
        val points = attrOrChildText(asgnEl, "Points").trim()
        val notes = attrOrChildText(asgnEl, "Notes").trim()

        val combinedFlags = "$score $points $notes".lowercase(Locale.US)
        val isMissing = combinedFlags.contains("missing") || combinedFlags.contains("not handed in")
        val isGraded = !isMissing && (
          Regex("\\d+(?:\\.\\d+)?\\s*/\\s*\\d+").containsMatchIn(points) ||
            Regex("\\d+(?:\\.\\d+)?\\s+out\\s+of\\s+\\d+", RegexOption.IGNORE_CASE).containsMatchIn(score) ||
            (score.isNotBlank() && !score.contains("not graded", ignoreCase = true) && !score.contains("not due", ignoreCase = true))
          )

        assignments += ParentVueAssignment(
          id = gbId,
          courseTitle = courseTitle,
          teacherName = teacher,
          measureTitle = measure,
          assignmentType = type,
          dueDateIso = dueDateIso,
          score = score,
          points = points,
          notes = notes,
          isMissing = isMissing,
          isGraded = isGraded,
        )
      }
    }
    return assignments.distinctBy { "${it.id}|${it.dueDateIso}|${it.measureTitle.lowercase(Locale.US)}" }
  }

  fun parseCalendarEvents(innerXml: String): List<ParentVueCalendarEvent> {
    extractSynergyError(innerXml)?.let { throw IllegalStateException(it) }
    val doc = parseXmlDocument(innerXml)
    val events = mutableListOf<ParentVueCalendarEvent>()
    val eventNodes = findElementsByLocalName(doc.documentElement, "EventList")
    for ((idx, el) in eventNodes.withIndex()) {
      val title = attrOrChildText(el, "Title").trim()
      val dateRaw = attrOrChildText(el, "Date").trim()
      val dateIso = parseDateIso(dateRaw) ?: continue
      if (title.isBlank()) continue
      val dayType = attrOrChildText(el, "DayType").trim()
      val startTime24 = parseTime24(attrOrChildText(el, "StartTime"))
      val viewType = attrOrChildText(el, "ViewType").trim()
      val lowerTitle = "$title $dayType".lowercase(Locale.US)
      val isNoSchool = dayType.equals("Holiday", ignoreCase = true) ||
        dayType.equals("NoSchool", ignoreCase = true) ||
        lowerTitle.contains("no school") ||
        lowerTitle.contains("student holiday") ||
        lowerTitle.contains("thanksgiving break") ||
        lowerTitle.contains("winter break") ||
        lowerTitle.contains("spring break")

      val description = buildString {
        if (viewType.isNotBlank()) append("ParentVUE $viewType")
        if (dayType.isNotBlank() && !dayType.equals("Regular", ignoreCase = true)) {
          if (isNotEmpty()) append(" • ")
          append(dayType)
        }
      }

      events += ParentVueCalendarEvent(
        id = "pv_cal_${dateIso}_${title.lowercase(Locale.US).hashCode()}_$idx",
        title = title,
        dateIso = dateIso,
        startTime24 = startTime24,
        dayType = dayType,
        description = description,
        isNoSchool = isNoSchool,
      )
    }
    return events.distinctBy { "${it.dateIso}|${it.title.lowercase(Locale.US)}" }
  }

  fun parsePxpMessages(innerXml: String, child: ParentVueChild): List<RawGmailMessage> {
    extractSynergyError(innerXml)?.let { throw IllegalStateException(it) }
    val doc = parseXmlDocument(innerXml)
    val messages = mutableListOf<RawGmailMessage>()
    val nodes = findElementsByLocalName(doc.documentElement, "MessageListing")
    for (el in nodes) {
      val id = attrOrChildText(el, "ID").ifBlank { attrOrChildText(el, "MessageGU") }.trim()
      val subject = attrOrChildText(el, "Subject").ifBlank { attrOrChildText(el, "SubjectNoHTML") }.trim()
      val from = attrOrChildText(el, "From").trim().ifBlank { "LCPS ParentVUE" }
      val dateRaw = attrOrChildText(el, "BeginDate").trim()
      val content = attrOrChildText(el, "Content").trim()
      if (subject.isBlank() && content.isBlank()) continue

      val enrichedSubject = if (subject.contains(child.firstName, ignoreCase = true)) {
        subject
      } else {
        "${child.grade} (${child.fullName}) - $subject".trim(' ', '-')
      }
      messages += RawGmailMessage(
        id = "pv_msg_${child.childIntId}_${id.ifBlank { subject.hashCode().toString() }}",
        sender = "$from (LCPS ParentVUE)",
        subject = enrichedSubject,
        dateHeader = dateRaw,
        bodyText = content.ifBlank { subject },
        snippet = subject,
      )
    }
    return messages
  }

  fun toWeeklyClasses(
    kidId: String,
    courses: List<ParentVueCourseClass>,
    schoolName: String,
  ): List<WeeklyClass> {
    if (courses.isEmpty()) return emptyList()
    val result = mutableListOf<WeeklyClass>()
    courses.forEachIndexed { idx, course ->
      val start = course.startTime24 ?: defaultPeriodStart(idx)
      val end = course.endTime24 ?: defaultPeriodEnd(idx)
      val location = buildString {
        if (course.teacherName.isNotBlank()) append(course.teacherName)
        if (course.roomName.isNotBlank()) {
          if (isNotEmpty()) append(" • ")
          append("Rm ${course.roomName}")
        }
        if (isEmpty() && schoolName.isNotBlank()) append(schoolName)
      }
      val notes = buildString {
        if (course.period.isNotBlank()) append("Period ${course.period}")
        if (course.teacherEmail.isNotBlank()) {
          if (isNotEmpty()) append(" • ")
          append(course.teacherEmail)
        }
        if (isNotEmpty()) append(" • ")
        append("Synced from LCPS ParentVUE")
      }
      val category = classifyCourseCategory(course.courseTitle)
      for (day in 1..5) {
        result += WeeklyClass(
          id = "pv_cls_${kidId}_${course.period.ifBlank { idx.toString() }}_${course.courseTitle.lowercase(Locale.US).hashCode()}_$day",
          kidId = kidId,
          title = course.courseTitle,
          subject = course.courseTitle,
          teacherOrLocation = location,
          dayOfWeek = day,
          startTime = start,
          endTime = end,
          category = category,
          notes = notes,
        )
      }
    }
    return result
  }

  fun toScheduleItemsFromAssignments(
    kidId: String,
    assignments: List<ParentVueAssignment>,
    syncDateLabel: String,
  ): List<ScheduleItem> {
    return assignments.map { a ->
      val type = classifyAssignmentType("${a.assignmentType} ${a.measureTitle}")
      val description = buildString {
        if (a.isMissing) append("MISSING in ParentVUE! ")
        if (a.score.isNotBlank()) append("Score: ${a.score}")
        if (a.points.isNotBlank()) {
          if (isNotEmpty()) append(" • ")
          append(a.points)
        }
        if (a.notes.isNotBlank()) {
          if (isNotEmpty()) append("\n")
          append(a.notes)
        }
        if (isEmpty()) append("Synced from LCPS ParentVUE Gradebook (${a.courseTitle}).")
      }
      val priority = when {
        a.isMissing -> ItemPriority.HIGH
        type == ScheduleItemType.TEST || type == ScheduleItemType.PROJECT -> ItemPriority.HIGH
        else -> ItemPriority.MEDIUM
      }
      val senderLabel = if (a.teacherName.isNotBlank()) {
        "LCPS ParentVUE • ${a.teacherName}"
      } else {
        "LCPS ParentVUE Gradebook"
      }
      ScheduleItem(
        id = "pv_asgn_${kidId}_${a.id}",
        kidId = kidId,
        title = a.measureTitle,
        description = description,
        itemType = type,
        dateIso = a.dueDateIso,
        subject = a.courseTitle,
        isCompleted = a.isGraded,
        priority = priority,
        sourceEmailId = "parentvue_gradebook",
        sourceSender = senderLabel,
        sourceSubject = "ParentVUE: ${a.courseTitle}",
        sourceDate = syncDateLabel,
      )
    }
  }

  fun toScheduleItemsFromCalendar(
    kidId: String,
    events: List<ParentVueCalendarEvent>,
    syncDateLabel: String,
  ): List<ScheduleItem> {
    return events.map { ev ->
      ScheduleItem(
        id = "pv_cal_${kidId}_${ev.dateIso}_${ev.title.lowercase(Locale.US).hashCode()}",
        kidId = kidId,
        title = ev.title,
        description = ev.description.ifBlank { "LCPS ParentVUE School Calendar" },
        itemType = if (ev.isNoSchool) ScheduleItemType.BREAK else ScheduleItemType.EVENT,
        dateIso = ev.dateIso,
        startTime = ev.startTime24,
        subject = "LCPS Calendar",
        priority = if (ev.isNoSchool) ItemPriority.LOW else ItemPriority.MEDIUM,
        sourceEmailId = "parentvue_calendar",
        sourceSender = "LCPS ParentVUE Calendar",
        sourceSubject = ev.title,
        sourceDate = syncDateLabel,
      )
    }
  }

  private fun classifyCourseCategory(title: String): ClassCategory {
    val lower = title.lowercase(Locale.US)
    return when {
      lower.contains("music") || lower.contains("band") || lower.contains("chorus") || lower.contains("strings") -> ClassCategory.MUSIC
      lower.contains("p.e.") || lower.contains("physical ed") || lower.contains("gym") -> ClassCategory.SPORTS
      else -> ClassCategory.SCHOOL_CORE
    }
  }

  private fun classifyAssignmentType(text: String): ScheduleItemType {
    val lower = text.lowercase(Locale.US)
    return when {
      lower.contains("test") || lower.contains("quiz") || lower.contains("exam") || lower.contains("assessment") || lower.contains("summative") -> ScheduleItemType.TEST
      lower.contains("project") || lower.contains("essay") || lower.contains("lab") || lower.contains("presentation") -> ScheduleItemType.PROJECT
      else -> ScheduleItemType.HOMEWORK
    }
  }

  private fun defaultPeriodStart(index: Int): String {
    val baseMinutes = (7 * 60 + 50) + (index.coerceAtMost(7) * 50)
    return "%02d:%02d".format(baseMinutes / 60, baseMinutes % 60)
  }

  private fun defaultPeriodEnd(index: Int): String {
    val baseMinutes = (7 * 60 + 50) + (index.coerceAtMost(7) * 50) + 45
    return "%02d:%02d".format(baseMinutes / 60, baseMinutes % 60)
  }

  internal fun parseDateIso(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return null
    val datePart = trimmed.substringBefore("T").trim()
    for (fmt in usDateFormats) {
      runCatching { return LocalDate.parse(datePart, fmt).toString() }
    }
    val tokenOnly = datePart.substringBefore(" ").trim()
    for (fmt in usDateFormats) {
      runCatching { return LocalDate.parse(tokenOnly, fmt).toString() }
    }
    return null
  }

  internal fun parseTime24(raw: String): String? {
    val trimmed = raw.trim().uppercase(Locale.US)
    if (trimmed.isBlank()) return null
    val normalized = trimmed.replace(Regex("\\s+"), " ")
    for (fmt in time12Formats) {
      runCatching {
        val t = LocalTime.parse(normalized, fmt)
        return "%02d:%02d".format(t.hour, t.minute)
      }
    }
    return null
  }

  internal fun extractFirstName(fullName: String): String {
    val clean = fullName.trim()
    return if (clean.contains(",")) {
      // Synergy often formats as "Byreddy, Ayush"
      clean.substringAfter(",").trim().substringBefore(" ")
    } else {
      clean.substringBefore(" ")
    }.ifBlank { clean }
  }

  private fun escapeXml(input: String): String {
    return input
      .replace("&", "&amp;")
      .replace("<", "&lt;")
      .replace(">", "&gt;")
      .replace("\"", "&quot;")
      .replace("'", "&apos;")
  }

  private fun parseXmlDocument(xml: String): Document {
    val factory = DocumentBuilderFactory.newInstance().apply {
      isNamespaceAware = true
      runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
      runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
      runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
    }
    val cleaned = xml.trimStart('\uFEFF', ' ', '\n', '\r', '\t')
    return factory.newDocumentBuilder().parse(InputSource(StringReader(cleaned)))
  }

  private fun findFirstElementByLocalName(root: Element?, localName: String): Element? {
    if (root == null) return null
    return findElementsByLocalName(root, localName).firstOrNull()
  }

  private fun findElementsByLocalName(root: Element?, localName: String): List<Element> {
    if (root == null) return emptyList()
    val result = mutableListOf<Element>()
    fun walk(node: Node) {
      if (node.nodeType == Node.ELEMENT_NODE) {
        val el = node as Element
        val name = el.localName ?: el.tagName.substringAfter(':')
        if (name.equals(localName, ignoreCase = true)) {
          result += el
        }
      }
      val children = node.childNodes
      for (i in 0 until children.length) {
        walk(children.item(i))
      }
    }
    walk(root)
    return result
  }

  private fun attrOrChildText(el: Element, name: String): String {
    val direct = el.getAttribute(name)
    if (!direct.isNullOrBlank()) return direct
    // Case-insensitive attribute fallback
    val attrs = el.attributes
    for (i in 0 until attrs.length) {
      val attr = attrs.item(i)
      if (attr.nodeName.equals(name, ignoreCase = true) && !attr.nodeValue.isNullOrBlank()) {
        return attr.nodeValue
      }
    }
    val children = el.childNodes
    for (i in 0 until children.length) {
      val child = children.item(i)
      if (child.nodeType == Node.ELEMENT_NODE) {
        val childEl = child as Element
        val childName = childEl.localName ?: childEl.tagName.substringAfter(':')
        if (childName.equals(name, ignoreCase = true)) {
          return childEl.textContent.orEmpty()
        }
      }
    }
    return ""
  }
}
