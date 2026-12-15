package com.kidplan.app.parentvue

import com.kidplan.app.data.DefaultAppData
import com.kidplan.app.data.KidPlanRepository
import com.kidplan.app.model.ItemPriority
import com.kidplan.app.model.ParentVueSyncConfig
import com.kidplan.app.model.ScheduleItemType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class ParentVueIntegrationTest {

  @Test
  fun normalizesPortalUrlsToPxpSoapEndpoint() {
    assertEquals(
      "https://portal.lcps.org/Service/PXPCommunication.asmx",
      ParentVueXmlParser.normalizeServiceUrl("portal.lcps.org"),
    )
    assertEquals(
      "https://portal.lcps.org/Service/PXPCommunication.asmx",
      ParentVueXmlParser.normalizeServiceUrl("https://portal.lcps.org/"),
    )
    assertEquals(
      "https://portal.lcps.org/Service/PXPCommunication.asmx",
      ParentVueXmlParser.normalizeServiceUrl("https://portal.lcps.org/Service/PXPCommunication.asmx"),
    )
  }

  @Test
  fun extractsInnerXmlFromSoapEnvelopeAndDetectsRtError() {
    val errorSoap = """
      <?xml version="1.0" encoding="utf-8"?>
      <soap:Envelope xmlns:soap="http://schemas.xmlsoap.org/soap/envelope/">
        <soap:Body>
          <ProcessWebServiceRequestResponse xmlns="http://edupoint.com/webservices/">
            <ProcessWebServiceRequestResult>&lt;RT_ERROR ERROR_MESSAGE="Invalid user id or password" /&gt;</ProcessWebServiceRequestResult>
          </ProcessWebServiceRequestResponse>
        </soap:Body>
      </soap:Envelope>
    """.trimIndent()

    val inner = ParentVueXmlParser.extractSoapResultXml(errorSoap)
    val err = ParentVueXmlParser.extractSynergyError(inner)
    assertEquals("Invalid user id or password", err)
  }

  @Test
  fun parsesChildListClassesGradebookCalendarAndMessages() {
    val childListXml = """
      <ChildList>
        <Child ChildIntID="0" OrgYearGU="ORG-1">
          <ChildName>Byreddy, Ayush</ChildName>
          <OrganizationName>Hovatter Elementary School</OrganizationName>
          <Grade>5</Grade>
        </Child>
        <Child ChildIntID="1" ChildName="Ashvik Byreddy" OrganizationName="Henrietta Lacks Elementary School" Grade="2" />
      </ChildList>
    """.trimIndent()

    val children = ParentVueXmlParser.parseChildList(childListXml)
    assertEquals(2, children.size)
    assertEquals("Ayush", children[0].firstName)
    assertEquals("Grade 5", children[0].grade)
    assertEquals("Hovatter Elementary School", children[0].schoolName)
    assertEquals("Ashvik", children[1].firstName)
    assertEquals("Grade 2", children[1].grade)

    val classXml = """
      <StudentClassSchedule>
        <ClassLists>
          <ClassListing Period="1" CourseTitle="Grade 5 Reading" RoomName="506" Teacher="Haley Koch" TeacherEmail="Haley.Koch@lcps.org" />
          <ClassListing Period="2" CourseTitle="Gr 5 Art" RoomName="Art1" Teacher="Haley Spofford" TeacherEmail="Haley.Spofford@lcps.org" />
        </ClassLists>
        <TodayScheduleInfoData>
          <SchoolInfos><SchoolInfo><Classes>
            <ClassInfo Period="1" ClassName="Grade 5 Reading" StartTime="8:00 AM" EndTime="9:15 AM" />
            <ClassInfo Period="2" ClassName="Gr 5 Art" StartTime="9:20 AM" EndTime="10:10 AM" />
          </Classes></SchoolInfo></SchoolInfos>
        </TodayScheduleInfoData>
      </StudentClassSchedule>
    """.trimIndent()

    val courses = ParentVueXmlParser.parseClassSchedule(classXml)
    assertEquals(2, courses.size)
    assertEquals("08:00", courses[0].startTime24)
    assertEquals("09:15", courses[0].endTime24)
    assertEquals("Haley Koch", courses[0].teacherName)

    val gradebookXml = """
      <Gradebook>
        <Courses>
          <Course Title="Grade 5 Science" Staff="Haley Koch">
            <Marks><Mark MarkName="Q2"><Assignments>
              <Assignment GradebookID="A101" Measure="Force &amp; Motion Unit Test" Type="Summative" DueDate="12/18/2026" Score="Not Graded" Points="100.00 Points Possible" Notes="" />
              <Assignment GradebookID="A102" Measure="Energy Lab Worksheet" Type="Homework" DueDate="12/16/2026" Score="Not Graded" Points="10 Points Possible" Notes="Missing" />
              <Assignment GradebookID="A103" Measure="Matter Quiz" Type="Quiz" DueDate="12/10/2026" Score="95 out of 100" Points="95/100" Notes="" />
            </Assignments></Mark></Marks>
          </Course>
        </Courses>
      </Gradebook>
    """.trimIndent()

    val assignments = ParentVueXmlParser.parseGradebookAssignments(gradebookXml)
    assertEquals(3, assignments.size)
    assertEquals("2026-12-18", assignments[0].dueDateIso)
    assertFalse(assignments[0].isGraded)
    assertTrue(assignments[1].isMissing)
    assertTrue(assignments[2].isGraded)

    val calXml = """
      <CalendarListing>
        <EventLists>
          <EventList Date="12/23/2026" Title="Winter Break - No School" DayType="Holiday" ViewType="School" />
          <EventList Date="12/17/2026" Title="Winter Concert" DayType="Regular" StartTime="6:30 PM" ViewType="School" />
        </EventLists>
      </CalendarListing>
    """.trimIndent()

    val events = ParentVueXmlParser.parseCalendarEvents(calXml)
    assertEquals(2, events.size)
    assertTrue(events[0].isNoSchool)
    assertEquals("18:30", events[1].startTime24)

    val msgXml = """
      <PXPMessagesData>
        <MessageListings>
          <MessageListing ID="M1" Subject="December Quiz" From="Haley Koch" BeginDate="12/15/2026" Content="Upcoming dates: Friday, December 18th: Geography Quiz" />
        </MessageListings>
      </PXPMessagesData>
    """.trimIndent()

    val pxpMsgs = ParentVueXmlParser.parsePxpMessages(msgXml, children[0])
    assertEquals(1, pxpMsgs.size)
    assertTrue(pxpMsgs[0].subject.contains("Ayush"))
  }

  @Test
  fun repositorySyncsParentVueMultiChildAndDeduplicatesOnResync() = runTest {
    val credStore = FakeParentVueCredentialStore()
    val fakeClient = FakeParentVueClient()
    val repo = KidPlanRepository(
      storageFile = null,
      parentVueCredentialStore = credStore,
      parentVueClient = fakeClient,
      initialState = DefaultAppData.createEmptyInitialState(),
    )

    repo.saveParentVueConfig(
      portalUrl = "https://portal.lcps.org",
      username = "kranthi_parent",
      password = "secret-password",
      autoSyncEnabled = true,
      syncIntervalHours = 6L,
      syncClasses = true,
      syncAssignments = true,
      syncCalendar = true,
      syncMessages = true,
    )

    assertTrue(repo.hasSavedParentVuePassword("kranthi_parent"))

    val firstSync = repo.syncParentVueNow(referenceDate = LocalDate.of(2026, 12, 15))
    val stateAfterFirst = repo.state.value

    // Both kids auto-created from ChildList
    assertEquals(2, stateAfterFirst.kids.size)
    assertNotNull(stateAfterFirst.kids.firstOrNull { it.name == "Ayush" && it.parentVueChildIntId == "0" })
    assertNotNull(stateAfterFirst.kids.firstOrNull { it.name == "Ashvik" && it.parentVueChildIntId == "1" })

    // Classes (1 course * 5 weekdays = 5 entries for Ayush) + assignments + calendar + PXP message task
    assertEquals(5, firstSync.newClassesAdded)
    assertTrue("Expected at least 3 items synced, got ${firstSync.newItemsAdded}", firstSync.newItemsAdded >= 3)
    assertTrue(stateAfterFirst.scheduleItems.any { it.title.contains("Force & Motion") && it.itemType == ScheduleItemType.TEST })
    assertTrue(stateAfterFirst.scheduleItems.any { it.title.contains("Energy Lab") && it.priority == ItemPriority.HIGH })
    assertTrue(stateAfterFirst.scheduleItems.any { it.title.contains("Winter Break") && it.itemType == ScheduleItemType.BREAK })

    // Re-syncing identical payload should not duplicate classes or items
    val secondSync = repo.syncParentVueNow(referenceDate = LocalDate.of(2026, 12, 15))
    assertEquals(0, secondSync.newClassesAdded)
    assertEquals(0, secondSync.newItemsAdded)
  }

  private class FakeParentVueCredentialStore : ParentVueCredentialStore {
    private var savedUser: String? = null
    private var savedPass: String? = null
    override fun savePassword(username: String, password: String) {
      savedUser = username.trim().lowercase()
      savedPass = password
    }
    override fun getPassword(username: String): String? =
      if (savedUser.equals(username.trim(), ignoreCase = true)) savedPass else null
    override fun hasPassword(username: String): Boolean = !getPassword(username).isNullOrBlank()
    override fun clearPassword() {
      savedUser = null
      savedPass = null
    }
  }

  private class FakeParentVueClient : ParentVueClient() {
    override suspend fun fetchAllParentVueData(
      portalUrl: String,
      username: String,
      password: String,
      config: ParentVueSyncConfig,
      referenceDate: LocalDate,
    ): ParentVueSyncPayload {
      val ayush = ParentVueChild("0", "Byreddy, Ayush", "Ayush", "Grade 5", "Hovatter Elementary School")
      val ashvik = ParentVueChild("1", "Byreddy, Ashvik", "Ashvik", "Grade 2", "Henrietta Lacks Elementary School")

      return ParentVueSyncPayload(
        children = listOf(
          ParentVueChildSyncBundle(
            child = ayush,
            classes = listOf(
              ParentVueCourseClass(
                period = "1",
                courseTitle = "Grade 5 Homeroom",
                roomName = "506",
                teacherName = "Haley Koch",
                teacherEmail = "Haley.Koch@lcps.org",
                startTime24 = "07:50",
                endTime24 = "14:35",
              ),
            ),
            assignments = listOf(
              ParentVueAssignment(
                id = "A101",
                courseTitle = "Science",
                teacherName = "Haley Koch",
                measureTitle = "Force & Motion Unit Test",
                assignmentType = "Summative",
                dueDateIso = "2026-12-18",
                score = "Not Graded",
                points = "100 Points Possible",
                notes = "",
                isMissing = false,
                isGraded = false,
              ),
              ParentVueAssignment(
                id = "A102",
                courseTitle = "Science",
                teacherName = "Haley Koch",
                measureTitle = "Energy Lab Worksheet",
                assignmentType = "Homework",
                dueDateIso = "2026-12-16",
                score = "Not Graded",
                points = "10 Points Possible",
                notes = "Missing",
                isMissing = true,
                isGraded = false,
              ),
            ),
            calendarEvents = listOf(
              ParentVueCalendarEvent(
                id = "C1",
                title = "Winter Break - No School",
                dateIso = "2026-12-23",
                startTime24 = null,
                dayType = "Holiday",
                description = "ParentVUE School Holiday",
                isNoSchool = true,
              ),
            ),
            messages = emptyList(),
          ),
          ParentVueChildSyncBundle(
            child = ashvik,
            classes = emptyList(),
            assignments = emptyList(),
            calendarEvents = emptyList(),
            messages = emptyList(),
          ),
        ),
      )
    }
  }
}
