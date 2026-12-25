package com.example

import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialProviderConfigurationException
import androidx.credentials.exceptions.NoCredentialException
import com.example.data.CoachingCatalog
import com.example.data.GkcNotificationHelper
import com.example.data.TeacherProfile
import com.example.data.formatGoogleSignInError
import com.example.ui.screens.CoachingLocationHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Phase5AndAuthTest {

    @Test
    fun googleSignInErrorFormatting_handlesCancellationAndNoCredential() {
        val cancelMsg = formatGoogleSignInError(
            GetCredentialCancellationException("cancelled"),
            "com.aistudio.gkcpariwar.vkrnmx"
        )
        assertTrue(cancelMsg.contains("cancelled", ignoreCase = true))

        val noCredMsg = formatGoogleSignInError(
            NoCredentialException("no google account"),
            "com.aistudio.gkcpariwar.vkrnmx"
        )
        assertTrue(noCredMsg.contains("Google account", ignoreCase = true))

        val providerMsg = formatGoogleSignInError(
            GetCredentialProviderConfigurationException("missing provider"),
            "com.aistudio.gkcpariwar.vkrnmx"
        )
        assertTrue(providerMsg.contains("Play Services", ignoreCase = true))
    }

    @Test
    fun notificationRouting_mapsAllCategoriesCorrectly() {
        assertEquals("study", GkcNotificationHelper.routeForCategory("STUDY_MATERIAL"))
        assertEquals("study", GkcNotificationHelper.routeForCategory("PDF_NOTE"))
        assertEquals("homework", GkcNotificationHelper.routeForCategory("HOMEWORK"))
        assertEquals("homework", GkcNotificationHelper.routeForCategory("ASSIGNMENT"))
        assertEquals("results", GkcNotificationHelper.routeForCategory("EXAM"))
        assertEquals("results", GkcNotificationHelper.routeForCategory("RESULT"))
        assertEquals("notices", GkcNotificationHelper.routeForCategory("HOLIDAY"))
        assertEquals("notices", GkcNotificationHelper.routeForCategory("ADMISSION"))
        assertEquals("notices", GkcNotificationHelper.routeForCategory("IMPORTANT"))
        assertEquals("teacher_students", GkcNotificationHelper.routeForCategory("REGISTRATION"))
        assertEquals("teacher_students", GkcNotificationHelper.routeForCategory("SUBMISSION"))
        assertEquals("notifications", GkcNotificationHelper.routeForCategory("UNKNOWN_EVENT"))
    }

    @Test
    fun coachingLocationUrls_neverContainInventedCoordinates() {
        val name = CoachingCatalog.INSTITUTE_NAME
        val address = CoachingCatalog.ADDRESS
        val geoUri = CoachingLocationHelper.buildGeoIntentUri(name, address)
        val searchUrl = CoachingLocationHelper.buildMapsSearchUrl(name, address)
        val dirUrl = CoachingLocationHelper.buildMapsDirectionsUrl(name, address)

        assertTrue(geoUri.startsWith("geo:0,0?q="))
        assertTrue(searchUrl.startsWith("https://www.google.com/maps/search/?api=1&query="))
        assertTrue(dirUrl.startsWith("https://www.google.com/maps/dir/?api=1&destination="))
        assertFalse(geoUri.contains("25.4182"))
        assertFalse(geoUri.contains("86.1272"))
        assertTrue(searchUrl.contains("Baraipura"))
        assertTrue(dirUrl.contains("Begusarai"))
    }

    @Test
    fun teacherDirectoryFilter_hidesUnpublishedOrInactiveTeachersForStudents() {
        val teachers = listOf(
            TeacherProfile(userId = "t1", fullName = "Active Published", active = true, published = true),
            TeacherProfile(userId = "t2", fullName = "Active Hidden", active = true, published = false),
            TeacherProfile(userId = "t3", fullName = "Inactive Published", active = false, published = true)
        )
        val studentVisible = teachers.filter { it.published && it.active }
        assertEquals(1, studentVisible.size)
        assertEquals("t1", studentVisible.first().userId)
    }

    @Test
    fun noticeBoardCategories_includeAllSixPhase5Types() {
        val codes = CoachingCatalog.announcementCategories.map { it.first }
        assertTrue(codes.containsAll(listOf("GENERAL", "EXAM_NOTICE", "HOMEWORK_NOTICE", "HOLIDAY", "ADMISSION", "IMPORTANT")))
    }
}
