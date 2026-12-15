package com.kidplan.app.parentvue

import com.kidplan.app.gmail.RawGmailMessage
import com.kidplan.app.model.ParentVueSyncConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate

data class ParentVueConnectionTestResult(
  val success: Boolean,
  val message: String,
  val childrenFound: List<ParentVueChild> = emptyList(),
)

data class ParentVueChildSyncBundle(
  val child: ParentVueChild,
  val classes: List<ParentVueCourseClass>,
  val assignments: List<ParentVueAssignment>,
  val calendarEvents: List<ParentVueCalendarEvent>,
  val messages: List<RawGmailMessage>,
  val warnings: List<String> = emptyList(),
)

data class ParentVueSyncPayload(
  val children: List<ParentVueChildSyncBundle>,
)

/**
 * Direct HTTPS SOAP client for Edupoint Synergy ParentVUE (LCPS: https://portal.lcps.org).
 * Communicates directly from the Android device to the district portal — no intermediary server.
 */
open class ParentVueClient {

  open suspend fun testConnection(
    portalUrl: String,
    username: String,
    password: String,
  ): ParentVueConnectionTestResult = withContext(Dispatchers.IO) {
    runCatching {
      val innerXml = callWebService(
        portalUrl = portalUrl,
        username = username,
        password = password,
        methodName = "ChildList",
        paramXml = "<Parms></Parms>",
      )
      val children = ParentVueXmlParser.parseChildList(innerXml)
      if (children.isEmpty()) {
        ParentVueConnectionTestResult(
          success = true,
          message = "Authenticated with ParentVUE, but no active students were returned in ChildList.",
          childrenFound = emptyList(),
        )
      } else {
        val summary = children.joinToString(", ") { c ->
          if (c.grade.isNotBlank()) "${c.fullName} (${c.grade})" else c.fullName
        }
        ParentVueConnectionTestResult(
          success = true,
          message = "Connected to LCPS ParentVUE! Found ${children.size} student(s): $summary",
          childrenFound = children,
        )
      }
    }.getOrElse { err ->
      ParentVueConnectionTestResult(
        success = false,
        message = friendlyErrorMessage(err),
      )
    }
  }

  open suspend fun fetchAllParentVueData(
    portalUrl: String,
    username: String,
    password: String,
    config: ParentVueSyncConfig,
    referenceDate: LocalDate = LocalDate.now(),
  ): ParentVueSyncPayload = withContext(Dispatchers.IO) {
    val childListXml = callWebService(
      portalUrl = portalUrl,
      username = username,
      password = password,
      methodName = "ChildList",
      paramXml = "<Parms></Parms>",
    )
    val children = ParentVueXmlParser.parseChildList(childListXml)

    val bundles = children.map { child ->
      val warnings = mutableListOf<String>()

      val classes = if (config.syncClasses) {
        runCatching {
          val xml = callWebService(
            portalUrl = portalUrl,
            username = username,
            password = password,
            methodName = "StudentClassList",
            paramXml = ParentVueXmlParser.buildChildParamXml(child.childIntId),
          )
          ParentVueXmlParser.parseClassSchedule(xml)
        }.onFailure { warnings += "Classes: ${it.message}" }.getOrDefault(emptyList())
      } else {
        emptyList()
      }

      val assignments = if (config.syncAssignments) {
        runCatching {
          val xml = callWebService(
            portalUrl = portalUrl,
            username = username,
            password = password,
            methodName = "Gradebook",
            paramXml = ParentVueXmlParser.buildChildParamXml(child.childIntId),
          )
          ParentVueXmlParser.parseGradebookAssignments(xml)
        }.onFailure { warnings += "Gradebook: ${it.message}" }.getOrDefault(emptyList())
      } else {
        emptyList()
      }

      val calendarEvents = if (config.syncCalendar) {
        runCatching {
          val xml = callWebService(
            portalUrl = portalUrl,
            username = username,
            password = password,
            methodName = "StudentCalendar",
            paramXml = ParentVueXmlParser.buildChildParamXml(
              childIntId = child.childIntId,
              extraElements = mapOf("RequestDate" to referenceDate.toString()),
            ),
          )
          ParentVueXmlParser.parseCalendarEvents(xml)
        }.onFailure { warnings += "Calendar: ${it.message}" }.getOrDefault(emptyList())
      } else {
        emptyList()
      }

      val messages = if (config.syncMessages) {
        runCatching {
          val xml = callWebService(
            portalUrl = portalUrl,
            username = username,
            password = password,
            methodName = "GetPXPMessages",
            paramXml = ParentVueXmlParser.buildChildParamXml(child.childIntId),
          )
          ParentVueXmlParser.parsePxpMessages(xml, child).take(12)
        }.onFailure { warnings += "Messages: ${it.message}" }.getOrDefault(emptyList())
      } else {
        emptyList()
      }

      ParentVueChildSyncBundle(
        child = child,
        classes = classes,
        assignments = assignments,
        calendarEvents = calendarEvents,
        messages = messages,
        warnings = warnings,
      )
    }

    ParentVueSyncPayload(children = bundles)
  }

  private fun callWebService(
    portalUrl: String,
    username: String,
    password: String,
    methodName: String,
    paramXml: String,
  ): String {
    val endpoint = ParentVueXmlParser.normalizeServiceUrl(portalUrl)
    val envelope = ParentVueXmlParser.buildSoapEnvelope(
      username = username,
      password = password,
      methodName = methodName,
      paramXml = paramXml,
      isParent = true,
    )

    val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
      requestMethod = "POST"
      connectTimeout = 15_000
      readTimeout = 25_000
      doInput = true
      doOutput = true
      instanceFollowRedirects = true
      setRequestProperty("Content-Type", "text/xml; charset=utf-8")
      setRequestProperty("SOAPAction", SOAP_ACTION)
      setRequestProperty("User-Agent", "KidPlan-Android/1.0")
    }

    try {
      val payloadBytes = envelope.toByteArray(Charsets.UTF_8)
      connection.setFixedLengthStreamingMode(payloadBytes.size)
      connection.outputStream.use { out ->
        out.write(payloadBytes)
      }

      val statusCode = connection.responseCode
      val stream = if (statusCode in 200..299) connection.inputStream else connection.errorStream
      val responseBody = stream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()

      if (statusCode !in 200..299) {
        throw IOException("HTTP $statusCode from ParentVUE ($endpoint).")
      }
      if (responseBody.contains("<html", ignoreCase = true) && !responseBody.contains("ProcessWebServiceRequestResult")) {
        throw IOException(
          "ParentVUE returned an HTML page instead of XML (the district portal may require web SSO or the URL is incorrect).",
        )
      }

      val innerXml = ParentVueXmlParser.extractSoapResultXml(responseBody)
      ParentVueXmlParser.extractSynergyError(innerXml)?.let { errMsg ->
        throw IllegalStateException(errMsg)
      }
      return innerXml
    } finally {
      connection.disconnect()
    }
  }

  private fun friendlyErrorMessage(err: Throwable): String {
    val raw = err.localizedMessage ?: err.message ?: "Unable to connect to ParentVUE."
    return when {
      raw.contains("Invalid user id or password", ignoreCase = true) ->
        "Invalid ParentVUE username or password. Verify your login at portal.lcps.org."
      raw.contains("Unable to resolve host", ignoreCase = true) || raw.contains("UnknownHost", ignoreCase = true) ->
        "Could not reach the ParentVUE server. Check your internet connection and portal URL."
      else -> raw
    }
  }

  companion object {
    private const val SOAP_ACTION = "\"http://edupoint.com/webservices/ProcessWebServiceRequest\""
  }
}
