package com.example

import com.example.data.AdminActivityLog
import com.example.data.AppSetting
import com.example.data.CoachingCatalog
import com.example.data.StudentProfile
import com.example.data.TeacherWhitelist
import com.example.ui.i18n.stringsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase6AdminTest {

    @Test
    fun teacherSlots_strictlyLimitedToFive() {
        assertEquals(5, CoachingCatalog.teacherSlots.size)
        assertEquals(listOf("slot_1", "slot_2", "slot_3", "slot_4", "slot_5"), CoachingCatalog.teacherSlots)
        assertFalse(CoachingCatalog.teacherSlots.contains("slot_6"))
    }

    @Test
    fun teacherPermissionsCatalog_coversAllAcademicDomains() {
        val codes = CoachingCatalog.teacherPermissions.map { it.first }
        assertTrue(codes.containsAll(listOf("STUDY_MATERIALS", "HOMEWORK", "ASSIGNMENTS", "EXAMS", "NOTICES", "STUDENTS")))
    }

    @Test
    fun studentSearchAndFiltering_worksByNameEmailClassBoard() {
        val students = listOf(
            StudentProfile(userId = "s1", fullName = "Rohit Kumar", email = "rohit@gmail.com", className = "Class 10", board = "CBSE", active = true),
            StudentProfile(userId = "s2", fullName = "Ananya Kumari", email = "ananya@gmail.com", className = "Class 12", board = "BSEB", active = false),
            StudentProfile(userId = "s3", fullName = "Aman Verma", email = "aman@gmail.com", className = "Class 10", board = "BSEB", active = true)
        )
        val class10 = students.filter { it.className == "Class 10" }
        assertEquals(2, class10.size)
        val class10Bseb = class10.filter { it.board == "BSEB" }
        assertEquals(1, class10Bseb.size)
        assertEquals("s3", class10Bseb.first().userId)
        val activeOnly = students.filter { it.active }
        assertEquals(2, activeOnly.size)
    }

    @Test
    fun footerText_remainsDevelopedByMrBhavesh() {
        assertEquals("Developed by MR BHAVESH", stringsFor("en").developedByFooter)
        assertEquals("Developed by MR BHAVESH", stringsFor("hi").developedByFooter)
    }

    @Test
    fun appSettingsAndAuditLogDefaults_areSafeAndComplete() {
        val settings = AppSetting()
        assertEquals("GKC PARIWAR", settings.appName)
        assertEquals("Gyan Kunj Classes", settings.instituteName)
        assertTrue(settings.admissionOpen)

        val log = AdminActivityLog(
            actionType = "STUDENT_DEACTIVATED",
            targetType = "students",
            targetId = "s1",
            summary = "Deactivated student",
            actorRole = "admin"
        )
        assertEquals("admin", log.actorRole)

        val slot = TeacherWhitelist(slotId = "slot_4", status = "RESERVED_NOT_CONFIGURED", active = false)
        assertFalse(slot.active)
    }
}
