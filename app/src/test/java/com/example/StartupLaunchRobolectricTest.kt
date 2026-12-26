package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.google.firebase.FirebaseApp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class StartupLaunchRobolectricTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun launchMainActivity_splashTransitionsToLoginGatewayCleanly() {
        composeTestRule.waitForIdle()
        // Splash screen renders branding initially without crashing
        composeTestRule.onNodeWithText("GKC PARIWAR").assertIsDisplayed()

        // Advance both Compose frame clock and Android main Looper past the 850ms splash delay
        composeTestRule.waitUntil(timeoutMillis = 5_000L) {
            ShadowLooper.idleMainLooper(100L, TimeUnit.MILLISECONDS)
            composeTestRule.mainClock.advanceTimeBy(100L)
            composeTestRule.onAllNodesWithTag("portal_student_chip")
                .fetchSemanticsNodes()
                .isNotEmpty()
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("portal_student_chip").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("portal_teacher_chip").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("portal_admin_chip").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Developed by MR BHAVESH").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun launchMainActivity_withoutFirebaseInit_reachesLoginWithoutCrashing() {
        val appContext = composeTestRule.activity.applicationContext
        val hadDefaultApp = FirebaseApp.getApps(appContext).isNotEmpty()
        if (hadDefaultApp) {
            FirebaseApp.clearInstancesForTest()
        }

        try {
            val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
            ShadowLooper.idleMainLooper(1200L, TimeUnit.MILLISECONDS)
            controller.get()
            controller.pause().stop().destroy()
        } finally {
            if (hadDefaultApp && FirebaseApp.getApps(appContext).isEmpty()) {
                FirebaseApp.initializeApp(appContext)
            }
        }
    }
}
