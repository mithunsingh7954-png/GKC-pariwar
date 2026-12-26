package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Groups
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AdminSettings
import com.example.data.AiConfig
import com.example.data.AppSetting
import com.example.data.Assignment
import com.example.data.Examination
import com.example.data.GkcNotificationHelper
import com.example.data.GkcRepository
import com.example.data.Homework
import com.example.data.HomeworkSubmission
import com.example.data.NetworkMonitor
import com.example.data.PreferencesManager
import com.example.data.StudentProfile
import com.example.data.Submission
import com.example.data.UserRole
import com.example.data.attemptAutoSignIn
import com.example.data.configureAppCheck
import com.example.data.performSignOut
import com.example.data.safeFirebaseAuth
import com.example.ui.i18n.AppStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.AccountDisabledScreen
import com.example.ui.screens.AdminConsoleDialog
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ClassesSubjectsDialog
import com.example.ui.screens.CoachingFeaturesScreen
import com.example.ui.screens.CoachingLocationScreen
import com.example.ui.screens.ContactUsScreen
import com.example.ui.screens.CreateAnnouncementDialog
import com.example.ui.screens.CreateAssignmentDialog
import com.example.ui.screens.CreateExaminationDialog
import com.example.ui.screens.CreateHomeworkDialog
import com.example.ui.screens.EditStudentProgressDialog
import com.example.ui.screens.GradeSubmissionDialog
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.NoticeBoardScreen
import com.example.ui.screens.NotificationCenterScreen
import com.example.ui.screens.NotificationsDialog
import com.example.ui.screens.OnboardingRoleSetupScreen
import com.example.ui.screens.ReviewHomeworkDialog
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashLoadingScreen
import com.example.ui.screens.StudentHomeworkScreen
import com.example.ui.screens.StudentResultsScreen
import com.example.ui.screens.StudyMaterialsScreen
import com.example.ui.screens.SubmitHomeworkDialog
import com.example.ui.screens.TakeExamDialog
import com.example.ui.screens.TeacherAcademicHubScreen
import com.example.ui.screens.TeacherAiControlsDialog
import com.example.ui.screens.TeacherStudentsScreen
import com.example.ui.screens.TeachersScreen
import com.example.ui.theme.GkcPariwarTheme
import com.example.viewmodel.AiAssistantViewModel
import com.example.viewmodel.GkcViewModel
import com.example.viewmodel.UiState
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    private val pendingRouteState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)
        GkcNotificationHelper.ensureChannel(this)
        pendingRouteState.value = intent?.getStringExtra(GkcNotificationHelper.EXTRA_TARGET_ROUTE)

        enableEdgeToEdge()
        setContent {
            GkcPariwarTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    val pendingRoute by pendingRouteState
                    AppContent(
                        pendingNotificationRoute = pendingRoute,
                        onConsumeNotificationRoute = { pendingRouteState.value = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(GkcNotificationHelper.EXTRA_TARGET_ROUTE)?.let { route ->
            pendingRouteState.value = route
        }
    }
}

private data class RoleNavTab(
    val id: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private fun navTabsForRole(isTeacherOrAdmin: Boolean, strings: AppStrings): List<RoleNavTab> {
    return if (isTeacherOrAdmin) {
        listOf(
            RoleNavTab("home", strings.navHome, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
            RoleNavTab("upload", strings.navUpload, Icons.Filled.CloudUpload, Icons.Outlined.CloudUpload, "nav_upload"),
            RoleNavTab(
                "teacher_homework",
                strings.navHomework,
                Icons.AutoMirrored.Filled.Assignment,
                Icons.AutoMirrored.Outlined.Assignment,
                "nav_homework"
            ),
            RoleNavTab("teacher_students", strings.navStudents, Icons.Filled.Groups, Icons.Outlined.Groups, "nav_students"),
            RoleNavTab("profile", strings.navProfile, Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
        )
    } else {
        listOf(
            RoleNavTab("home", strings.navHome, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
            RoleNavTab("study", strings.navStudy, Icons.Filled.MenuBook, Icons.Outlined.MenuBook, "nav_study"),
            RoleNavTab(
                "student_homework",
                strings.navHomework,
                Icons.AutoMirrored.Filled.Assignment,
                Icons.AutoMirrored.Outlined.Assignment,
                "nav_homework"
            ),
            RoleNavTab("student_results", strings.navResults, Icons.Filled.BarChart, Icons.Outlined.BarChart, "nav_results"),
            RoleNavTab("profile", strings.navProfile, Icons.Filled.Person, Icons.Outlined.Person, "nav_profile")
        )
    }
}

@Composable
fun AppContent(
    pendingNotificationRoute: String? = null,
    onConsumeNotificationRoute: () -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember(context) { PreferencesManager(context) }
    val language by prefs.languageFlow.collectAsStateWithLifecycle(initialValue = "en")
    val strings = remember(language) { stringsFor(language) }

    val firebaseAuth = remember(context) { safeFirebaseAuth(context) }

    var currentUser by remember { mutableStateOf(firebaseAuth?.currentUser) }
    var isSplashDone by remember { mutableStateOf(false) }
    var selectedPortal by rememberSaveable { mutableStateOf("student") }
    var authScreenError by remember {
        mutableStateOf(
            if (firebaseAuth == null) {
                "Firebase configuration (google-services.json) is missing in this APK build. Add app/google-services.json or set the GOOGLE_SERVICES_JSON_BASE64 secret before building to enable Google Sign-In and Firebase services."
            } else {
                null
            }
        )
    }

    DisposableEffect(firebaseAuth) {
        if (firebaseAuth == null) {
            onDispose {}
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
            }
            firebaseAuth.addAuthStateListener(listener)
            onDispose { firebaseAuth.removeAuthStateListener(listener) }
        }
    }

    LaunchedEffect(firebaseAuth) {
        if (firebaseAuth != null) {
            val credentialManager = CredentialManager.create(context)
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = firebaseAuth.currentUser },
                onUnauthenticated = {},
                scope = scope
            )
        }
        delay(850L)
        isSplashDone = true
    }

    if (!isSplashDone) {
        SplashLoadingScreen(strings = strings)
        return
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            strings = strings,
            language = language,
            selectedPortal = selectedPortal,
            externalError = authScreenError,
            onClearExternalError = { authScreenError = null },
            onPortalSelected = { selectedPortal = it },
            onLanguageToggle = {
                val next = if (language == "hi") "en" else "hi"
                scope.launch { prefs.setLanguage(next) }
            },
            onAuthSuccess = {
                authScreenError = null
                currentUser = safeFirebaseAuth(context)?.currentUser
            }
        )
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedGkcApp(
                currentUserId = uid,
                userEmail = user.email.orEmpty(),
                userPhone = user.phoneNumber.orEmpty(),
                displayName = user.displayName.orEmpty(),
                photoUrl = user.photoUrl?.toString().orEmpty(),
                defaultPortal = selectedPortal,
                pendingNotificationRoute = pendingNotificationRoute,
                onConsumeNotificationRoute = onConsumeNotificationRoute,
                onAuthRejected = { reason ->
                    authScreenError = reason
                    val credentialManager = CredentialManager.create(context)
                    performSignOut(credentialManager = credentialManager, scope = scope) {
                        currentUser = null
                    }
                }
            )
        }
    }
}

@Composable
private fun AuthenticatedGkcApp(
    currentUserId: String,
    userEmail: String,
    userPhone: String,
    displayName: String,
    photoUrl: String,
    defaultPortal: String,
    pendingNotificationRoute: String? = null,
    onConsumeNotificationRoute: () -> Unit = {},
    onAuthRejected: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val gkcVm: GkcViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                GkcViewModel(
                    repository = GkcRepository(db),
                    prefs = PreferencesManager(app),
                    networkMonitor = NetworkMonitor(app),
                    currentUserId = currentUserId,
                    defaultPortal = defaultPortal
                )
            }
        }
    )

    val aiVm: AiAssistantViewModel = viewModel(
        key = "ai_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                val monitor = NetworkMonitor(app)
                AiAssistantViewModel(
                    repository = GkcRepository(db),
                    currentUserId = currentUserId,
                    networkChecker = { gkcVm.isOnline.value && monitor.isCurrentlyOnline() }
                )
            }
        }
    )

    val language by gkcVm.language.collectAsStateWithLifecycle()
    val strings = remember(language) { stringsFor(language) }
    val isOnline by gkcVm.isOnline.collectAsStateWithLifecycle()
    val isBusy by gkcVm.isBusy.collectAsStateWithLifecycle()
    val actionMessage by gkcVm.actionMessage.collectAsStateWithLifecycle()
    val actionError by gkcVm.actionError.collectAsStateWithLifecycle()
    val accountState by gkcVm.userAccountState.collectAsStateWithLifecycle()
    val portalVerified by gkcVm.portalVerified.collectAsStateWithLifecycle()
    val portalAuthError by gkcVm.portalAuthError.collectAsStateWithLifecycle()
    val isAdminAllowlisted by gkcVm.isAdminAllowlisted.collectAsStateWithLifecycle()
    val skippedStudentSetup by gkcVm.skippedStudentSetup.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(actionMessage, actionError) {
        val msg = actionError ?: actionMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            gkcVm.clearFeedback()
        }
    }

    LaunchedEffect(portalAuthError) {
        val err = portalAuthError
        if (!err.isNullOrBlank()) {
            onAuthRejected(err)
        }
    }

    val doLogout: () -> Unit = {
        performSignOut(credentialManager = credentialManager, scope = scope)
    }

    if (!portalVerified || portalAuthError != null) {
        SplashLoadingScreen(strings = strings)
        return
    }

    when (val accState = accountState) {
        is UiState.Loading -> SplashLoadingScreen(strings = strings)
        is UiState.Error -> {
            OnboardingRoleSetupScreen(
                strings = strings,
                userId = currentUserId,
                userEmail = userEmail,
                userPhone = userPhone,
                defaultName = displayName,
                photoUrl = photoUrl,
                isBusy = isBusy,
                actionError = accState.message,
                onRegisterStudent = gkcVm::registerOrUpdateStudent,
                onSkipForNow = gkcVm::skipStudentProfilePrompt,
                onLogout = doLogout
            )
        }
        is UiState.Success -> {
            val account = accState.data
            if (account != null && !account.active) {
                AccountDisabledScreen(
                    fullName = account.fullName,
                    email = account.email,
                    onLogout = doLogout
                )
            } else if (account == null || (account.role == "student" && !account.profileCompleted && !skippedStudentSetup)) {
                OnboardingRoleSetupScreen(
                    strings = strings,
                    userId = currentUserId,
                    userEmail = account?.email?.ifBlank { userEmail } ?: userEmail,
                    userPhone = account?.mobileNumber?.ifBlank { userPhone } ?: userPhone,
                    defaultName = account?.fullName?.ifBlank { displayName } ?: displayName,
                    photoUrl = account?.photoUrl?.ifBlank { photoUrl } ?: photoUrl,
                    isBusy = isBusy,
                    actionError = actionError,
                    onRegisterStudent = gkcVm::registerOrUpdateStudent,
                    onSkipForNow = gkcVm::skipStudentProfilePrompt,
                    onLogout = doLogout
                )
            } else {
                GkcMainShell(
                    strings = strings,
                    language = language,
                    isOnline = isOnline,
                    isBusy = isBusy,
                    isAdminIdentity = isAdminAllowlisted,
                    account = account,
                    gkcVm = gkcVm,
                    aiVm = aiVm,
                    snackbarHostState = snackbarHostState,
                    pendingNotificationRoute = pendingNotificationRoute,
                    onConsumeNotificationRoute = onConsumeNotificationRoute,
                    onLogout = doLogout
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GkcMainShell(
    strings: AppStrings,
    language: String,
    isOnline: Boolean,
    isBusy: Boolean,
    isAdminIdentity: Boolean,
    account: com.example.data.UserAccount,
    gkcVm: GkcViewModel,
    aiVm: AiAssistantViewModel,
    snackbarHostState: SnackbarHostState,
    pendingNotificationRoute: String? = null,
    onConsumeNotificationRoute: () -> Unit = {},
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val role = UserRole.fromRaw(account.role)
    val isTeacherOrAdmin = role == UserRole.TEACHER || role == UserRole.ADMIN
    val navTabs = remember(isTeacherOrAdmin, strings) { navTabsForRole(isTeacherOrAdmin, strings) }

    var selectedTabIndex by rememberSaveable(isTeacherOrAdmin) { mutableIntStateOf(0) }
    var subScreen by rememberSaveable { mutableStateOf<String?>(null) }

    // Modal triggers
    var showUploadMaterialExternal by remember { mutableStateOf(false) }
    var showCreateHomework by remember { mutableStateOf(false) }
    var showCreateAssignment by remember { mutableStateOf(false) }
    var showCreateExam by remember { mutableStateOf(false) }
    var showCreateAnnouncement by remember { mutableStateOf(false) }
    var showClassesSubjects by remember { mutableStateOf(false) }
    var showNotifications by remember { mutableStateOf(false) }
    var showAdminConsole by remember { mutableStateOf(false) }
    var showTeacherAiControls by remember { mutableStateOf(false) }
    var activeHomeworkToSubmit by remember { mutableStateOf<Homework?>(null) }
    var activeHomeworkToReview by remember { mutableStateOf<HomeworkSubmission?>(null) }
    var activeAssignmentToSubmit by remember { mutableStateOf<Assignment?>(null) }
    var activeSubmissionToGrade by remember { mutableStateOf<Submission?>(null) }
    var activeStudentToEdit by remember { mutableStateOf<StudentProfile?>(null) }
    var activeExamToTake by remember { mutableStateOf<Examination?>(null) }

    val studentProfileState by gkcVm.myStudentProfileState.collectAsStateWithLifecycle()
    val allStudentsState by gkcVm.allStudentsState.collectAsStateWithLifecycle()
    val hasMoreStudents by gkcVm.hasMoreStudents.collectAsStateWithLifecycle()
    val isLoadingMoreStudents by gkcVm.isLoadingMoreStudents.collectAsStateWithLifecycle()
    val allUsersState by gkcVm.allUsersState.collectAsStateWithLifecycle()
    val whitelistState by gkcVm.teacherWhitelistState.collectAsStateWithLifecycle()
    val teachersState by gkcVm.teachersState.collectAsStateWithLifecycle()
    val classesState by gkcVm.classesState.collectAsStateWithLifecycle()
    val subjectsState by gkcVm.subjectsState.collectAsStateWithLifecycle()
    val studyMaterialsState by gkcVm.studyMaterialsState.collectAsStateWithLifecycle()
    val filteredMaterials by gkcVm.filteredMaterialsState.collectAsStateWithLifecycle()
    val homeworkState by gkcVm.homeworkState.collectAsStateWithLifecycle()
    val homeworkSubmissionsState by gkcVm.homeworkSubmissionsState.collectAsStateWithLifecycle()
    val assignmentsState by gkcVm.assignmentsState.collectAsStateWithLifecycle()
    val submissionsState by gkcVm.submissionsState.collectAsStateWithLifecycle()
    val examsState by gkcVm.examinationsState.collectAsStateWithLifecycle()
    val examSubmissionsState by gkcVm.examSubmissionsState.collectAsStateWithLifecycle()
    val resultsState by gkcVm.resultsState.collectAsStateWithLifecycle()
    val announcementsState by gkcVm.announcementsState.collectAsStateWithLifecycle()
    val notificationsState by gkcVm.notificationsState.collectAsStateWithLifecycle()
    val notificationHistoryState by gkcVm.notificationHistoryState.collectAsStateWithLifecycle()
    val admissionEnquiriesState by gkcVm.admissionEnquiriesState.collectAsStateWithLifecycle()
    val shownNotificationIds by gkcVm.shownNotificationIds.collectAsStateWithLifecycle()
    val appSettingsState by gkcVm.appSettingsState.collectAsStateWithLifecycle()
    val adminSettingsState by gkcVm.adminSettingsState.collectAsStateWithLifecycle()
    val adminActivityLogsState by gkcVm.adminActivityLogsState.collectAsStateWithLifecycle()
    val downloadedIds by gkcVm.downloadedIds.collectAsStateWithLifecycle()
    val notificationsEnabled by gkcVm.notificationsEnabled.collectAsStateWithLifecycle()
    val autoVoiceReply by gkcVm.autoVoiceReply.collectAsStateWithLifecycle()
    val searchQuery by gkcVm.searchQuery.collectAsStateWithLifecycle()
    val classFilter by gkcVm.classFilter.collectAsStateWithLifecycle()
    val subjectFilter by gkcVm.subjectFilter.collectAsStateWithLifecycle()
    val typeFilter by gkcVm.typeFilter.collectAsStateWithLifecycle()

    val aiConfigState by gkcVm.aiConfigState.collectAsStateWithLifecycle()
    val allAiUsageState by gkcVm.allAiUsageState.collectAsStateWithLifecycle()

    val aiSessionId by aiVm.currentSessionId.collectAsStateWithLifecycle()
    val aiConfig by aiVm.aiConfigState.collectAsStateWithLifecycle()
    val aiUsageToday by aiVm.myAiUsageTodayState.collectAsStateWithLifecycle()
    val aiConversationsState by aiVm.conversationsState.collectAsStateWithLifecycle()
    val aiMessagesState by aiVm.messagesState.collectAsStateWithLifecycle()
    val aiChatUiState by aiVm.chatUiState.collectAsStateWithLifecycle()
    val aiAttachment by aiVm.pendingAttachment.collectAsStateWithLifecycle()

    LaunchedEffect(account.fullName, account.role, account.className, account.board, language) {
        aiVm.updateUserContext(
            fullName = account.fullName,
            role = account.role,
            className = account.className,
            board = account.board,
            preferredLanguage = language
        )
    }

    val appSettings = (appSettingsState as? UiState.Success)?.data ?: AppSetting()
    val adminSettings = (adminSettingsState as? UiState.Success)?.data ?: AdminSettings()
    val effectiveAiConfig = (aiConfigState as? UiState.Success)?.data ?: aiConfig
    val allAiUsage = (allAiUsageState as? UiState.Success)?.data.orEmpty()
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val allStudents = (allStudentsState as? UiState.Success)?.data.orEmpty()
    val allUsers = (allUsersState as? UiState.Success)?.data.orEmpty()
    val whitelist = (whitelistState as? UiState.Success)?.data.orEmpty()
    val classes = (classesState as? UiState.Success)?.data.orEmpty()
    val subjects = (subjectsState as? UiState.Success)?.data.orEmpty()
    val allMaterials = (studyMaterialsState as? UiState.Success)?.data.orEmpty()

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* graceful: in-app Firestore notifications remain active even if OS permission is denied */ }

    LaunchedEffect(account.userId, notificationsEnabled) {
        if (notificationsEnabled &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !GkcNotificationHelper.hasNotificationPermission(context)
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    LaunchedEffect(account.userId, account.role, account.className, account.board) {
        gkcVm.syncFcmToken(context, account.role, account.className, account.board)
    }

    LaunchedEffect(notifications, notificationsEnabled) {
        if (notificationsEnabled) {
            val newestUnread = notifications.firstOrNull { !it.read && it.id.isNotBlank() && it.id !in shownNotificationIds }
            if (newestUnread != null) {
                GkcNotificationHelper.showSystemNotification(
                    context = context,
                    dedupKey = newestUnread.id,
                    title = newestUnread.title,
                    body = newestUnread.body,
                    category = newestUnread.category,
                    targetRoute = newestUnread.targetRoute,
                    relatedId = newestUnread.relatedId
                )
                gkcVm.recordShownNotificationId(newestUnread.id)
            }
        }
    }

    val navigateNotificationRoute: (String) -> Unit = { route ->
        when (route) {
            "study" -> { subScreen = null; selectedTabIndex = 1 }
            "homework" -> { subScreen = null; selectedTabIndex = 2 }
            "results", "teacher_students" -> { subScreen = null; selectedTabIndex = 3 }
            "notices" -> subScreen = "notices"
            "contact" -> subScreen = "contact"
            "location" -> subScreen = "location"
            "features" -> subScreen = "features"
            "teachers" -> subScreen = "teachers"
            "ai" -> subScreen = "ai"
            else -> subScreen = "notifications"
        }
    }

    LaunchedEffect(pendingNotificationRoute) {
        if (!pendingNotificationRoute.isNullOrBlank()) {
            navigateNotificationRoute(pendingNotificationRoute)
            onConsumeNotificationRoute()
        }
    }

    when (subScreen) {
        "admin" -> {
            val allTeachersList = (teachersState as? UiState.Success)?.data.orEmpty()
            val allHomework = (homeworkState as? UiState.Success)?.data.orEmpty()
            val allHomeworkSubs = (homeworkSubmissionsState as? UiState.Success)?.data.orEmpty()
            val allAssignments = (assignmentsState as? UiState.Success)?.data.orEmpty()
            val allSubmissions = (submissionsState as? UiState.Success)?.data.orEmpty()
            val allExams = (examsState as? UiState.Success)?.data.orEmpty()
            val allResults = (resultsState as? UiState.Success)?.data.orEmpty()
            val allNotices = (announcementsState as? UiState.Success)?.data.orEmpty()
            val allNotifHistory = (notificationHistoryState as? UiState.Success)?.data.orEmpty()
            val allLogs = (adminActivityLogsState as? UiState.Success)?.data.orEmpty()
            AdminPanelScreen(
                account = account,
                isAdminAllowlisted = isAdminIdentity,
                whitelist = whitelist,
                teachers = allTeachersList,
                students = allStudents,
                users = allUsers,
                materials = allMaterials,
                homeworkList = allHomework,
                homeworkSubmissions = allHomeworkSubs,
                assignments = allAssignments,
                assignmentSubmissions = allSubmissions,
                examinations = allExams,
                results = allResults,
                announcements = allNotices,
                notificationHistory = allNotifHistory,
                activityLogs = allLogs,
                appSettings = appSettings,
                adminSettings = adminSettings,
                aiConfig = effectiveAiConfig,
                allAiUsage = allAiUsage,
                onSaveWhitelistSlot = gkcVm::saveTeacherWhitelistSlot,
                onSetTeacherAccessActive = gkcVm::setTeacherAccessActive,
                onRevokeTeacherAccess = gkcVm::revokeTeacherAccess,
                onSaveAdminAllowlist = gkcVm::saveAdminAllowlist,
                onSetStudentActive = gkcVm::setStudentActive,
                onAdminUpdateStudent = gkcVm::adminUpdateStudentProfile,
                onSetMaterialPublished = gkcVm::toggleStudyMaterialPublished,
                onDeleteMaterial = gkcVm::deleteStudyMaterial,
                onEditMaterial = {
                    subScreen = null
                    selectedTabIndex = 1
                },
                onSetHomeworkPublished = gkcVm::setHomeworkPublished,
                onDeleteHomework = gkcVm::deleteHomework,
                onSetAssignmentPublished = gkcVm::setAssignmentPublished,
                onDeleteAssignment = gkcVm::deleteAssignment,
                onSetExamStatus = gkcVm::setExaminationStatus,
                onDeleteExam = gkcVm::deleteExamination,
                onOpenCreateNotice = { showCreateAnnouncement = true },
                onUpdateNotice = gkcVm::updateAnnouncement,
                onToggleNoticePublished = gkcVm::toggleAnnouncementPublished,
                onDeleteNotice = gkcVm::deleteAnnouncement,
                onSaveSettings = gkcVm::saveAppSettings,
                onSaveAiConfig = gkcVm::saveAiConfig,
                hasMoreStudents = hasMoreStudents,
                isLoadingMoreStudents = isLoadingMoreStudents,
                onLoadMoreStudents = gkcVm::loadMoreStudents,
                onBack = { subScreen = null }
            )
            if (showCreateAnnouncement) {
                CreateAnnouncementDialog(
                    onDismiss = { showCreateAnnouncement = false },
                    onPublish = { title, msg, category, targetClass, targetBoard, priority, noticeDate, attachUrl, attachName, published ->
                        gkcVm.publishAnnouncement(
                            title = title,
                            message = msg,
                            category = category,
                            targetClass = targetClass,
                            targetBoard = targetBoard,
                            priority = priority,
                            noticeDate = noticeDate,
                            attachmentUrl = attachUrl,
                            attachmentName = attachName,
                            published = published,
                            authorName = account.fullName,
                            authorRole = account.role
                        )
                        showCreateAnnouncement = false
                    }
                )
            }
            return
        }
        "features" -> {
            CoachingFeaturesScreen(
                strings = strings,
                onOpenLocation = { subScreen = "location" },
                onOpenTeachers = { subScreen = "teachers" },
                onOpenContact = { subScreen = "contact" },
                onBack = { subScreen = null }
            )
            return
        }
        "location" -> {
            CoachingLocationScreen(
                strings = strings,
                appSettings = appSettings,
                isAdmin = role == UserRole.ADMIN,
                onSaveLocationSettings = { address, phone, hours, verified ->
                    gkcVm.saveAppSettings(
                        instituteName = appSettings.instituteName,
                        tagline = appSettings.tagline,
                        address = address,
                        contactPhone = phone,
                        contactEmail = appSettings.contactEmail,
                        weeklyTestSchedule = appSettings.weeklyTestSchedule,
                        officeHours = hours,
                        locationVerified = verified,
                        admissionOpen = appSettings.admissionOpen,
                        defaultLanguage = appSettings.defaultLanguage
                    )
                },
                onBack = { subScreen = null }
            )
            return
        }
        "notices" -> {
            NoticeBoardScreen(
                account = account,
                announcementsState = announcementsState,
                onOpenCreateNotice = { showCreateAnnouncement = true },
                onTogglePublished = gkcVm::toggleAnnouncementPublished,
                onDeleteNotice = gkcVm::deleteAnnouncement,
                onBack = { subScreen = null }
            )
            if (showCreateAnnouncement) {
                CreateAnnouncementDialog(
                    onDismiss = { showCreateAnnouncement = false },
                    onPublish = { title, msg, category, targetClass, targetBoard, priority, noticeDate, attachUrl, attachName, published ->
                        gkcVm.publishAnnouncement(
                            title = title,
                            message = msg,
                            category = category,
                            targetClass = targetClass,
                            targetBoard = targetBoard,
                            priority = priority,
                            noticeDate = noticeDate,
                            attachmentUrl = attachUrl,
                            attachmentName = attachName,
                            published = published,
                            authorName = account.fullName,
                            authorRole = account.role
                        )
                        showCreateAnnouncement = false
                    }
                )
            }
            return
        }
        "notifications" -> {
            NotificationCenterScreen(
                account = account,
                notificationsState = notificationsState,
                historyState = notificationHistoryState,
                onMarkRead = gkcVm::markNotificationRead,
                onMarkAllRead = gkcVm::markAllNotificationsRead,
                onSendNotification = gkcVm::sendTargetedNotification,
                onNavigateRoute = navigateNotificationRoute,
                onBack = { subScreen = null }
            )
            return
        }
        "contact" -> {
            ContactUsScreen(
                account = account,
                appSettings = appSettings,
                enquiriesState = admissionEnquiriesState,
                onSubmitEnquiry = gkcVm::submitAdmissionEnquiry,
                onUpdateEnquiryStatus = gkcVm::updateAdmissionEnquiryStatus,
                onOpenLocation = { subScreen = "location" },
                onBack = { subScreen = null }
            )
            return
        }
        "ai" -> {
            BackHandler { subScreen = null }
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    TopAppBar(
                        title = { Text(strings.aiAssistantTitle) },
                        navigationIcon = {
                            IconButton(
                                onClick = { subScreen = null },
                                modifier = Modifier.testTag("ai_back_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        }
                    )
                }
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    AiAssistantScreen(
                        strings = strings,
                        account = account,
                        isOnline = isOnline,
                        language = language,
                        autoVoiceReply = autoVoiceReply,
                        currentSessionId = aiSessionId,
                        aiConfig = effectiveAiConfig,
                        usageToday = aiUsageToday,
                        conversationsState = aiConversationsState,
                        messagesState = aiMessagesState,
                        chatUiState = aiChatUiState,
                        pendingAttachment = aiAttachment,
                        onToggleLanguage = {
                            gkcVm.setLanguage(if (language == "hi") "en" else "hi")
                        },
                        onToggleAutoVoiceReply = { gkcVm.setAutoVoiceReply(!autoVoiceReply) },
                        onAttachImage = aiVm::attachImage,
                        onAttachDocument = aiVm::attachDocument,
                        onAttachAudio = aiVm::attachAudio,
                        onClearAttachment = aiVm::clearAttachment,
                        onSendMessage = { msg -> aiVm.sendMessage(msg, language) },
                        onRegenerateMessage = { targetId -> aiVm.regenerateLastResponse(language, targetId) },
                        onNewChat = aiVm::startNewChat,
                        onClearChat = aiVm::clearCurrentChat,
                        onSelectSession = aiVm::selectSession,
                        onDeleteSession = aiVm::deleteConversation,
                        onOpenAiControls = {
                            if (role == UserRole.ADMIN) subScreen = "admin"
                            else showTeacherAiControls = true
                        },
                        onDismissError = aiVm::dismissError
                    )
                }
            }
            if (showTeacherAiControls) {
                TeacherAiControlsDialog(
                    aiConfig = effectiveAiConfig,
                    allAiUsage = allAiUsage,
                    onUpdateDisabledClasses = gkcVm::updateAiDisabledClasses,
                    onDismiss = { showTeacherAiControls = false }
                )
            }
            return
        }
        "teachers" -> {
            BackHandler { subScreen = null }
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                topBar = {
                    TopAppBar(
                        title = { Text(strings.teachersDirectory) },
                        navigationIcon = {
                            IconButton(
                                onClick = { subScreen = null },
                                modifier = Modifier.testTag("teachers_back_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                            }
                        }
                    )
                }
            ) { innerPadding ->
                Box(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                    TeachersScreen(
                        strings = strings,
                        account = account,
                        teachersState = teachersState,
                        onUpdateTeacher = gkcVm::updateTeacherProfile,
                        onToggleTeacherPublished = gkcVm::setTeacherPublished
                    )
                }
            }
            return
        }
    }

    val safeTabIndex = selectedTabIndex.coerceIn(0, navTabs.lastIndex)

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar {
                        navTabs.forEachIndexed { idx, tab ->
                            val selected = safeTabIndex == idx
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTabIndex = idx },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail {
                        navTabs.forEachIndexed { idx, tab ->
                            val selected = safeTabIndex == idx
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTabIndex = idx },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (safeTabIndex) {
                        0 -> HomeScreen(
                            strings = strings,
                            account = account,
                            studentProfile = (studentProfileState as? UiState.Success)?.data,
                            allStudents = allStudents,
                            classesList = classes,
                            materialsList = allMaterials,
                            homeworkState = homeworkState,
                            homeworkSubmissionsState = homeworkSubmissionsState,
                            assignmentsState = assignmentsState,
                            submissionsState = submissionsState,
                            examsState = examsState,
                            resultsState = resultsState,
                            announcementsState = announcementsState,
                            notifications = notifications,
                            isOnline = isOnline,
                            onOpenAiAssistant = { subScreen = "ai" },
                            onOpenTeachersDirectory = { subScreen = "teachers" },
                            onOpenStudyOrUploadTab = { selectedTabIndex = 1 },
                            onOpenHomeworkTab = { selectedTabIndex = 2 },
                            onOpenResultsOrStudentsTab = { selectedTabIndex = 3 },
                            onOpenUploadMaterial = {
                                selectedTabIndex = 1
                                showUploadMaterialExternal = true
                            },
                            onOpenCreateHomework = { showCreateHomework = true },
                            onOpenCreateAssignment = { showCreateAssignment = true },
                            onOpenCreateExam = { showCreateExam = true },
                            onOpenCreateAnnouncement = { showCreateAnnouncement = true },
                            onOpenClassesSubjects = { showClassesSubjects = true },
                            onOpenAdminConsole = { subScreen = "admin" },
                            onOpenNotifications = { subScreen = "notifications" },
                            onOpenNoticeBoard = { subScreen = "notices" },
                            onOpenContactUs = { subScreen = "contact" },
                            onOpenCoachingFeatures = { subScreen = "features" },
                            onOpenCoachingLocation = { subScreen = "location" },
                            onOpenTeacherAiControls = { showTeacherAiControls = true },
                            onTakeExam = { activeExamToTake = it },
                            onDeleteAnnouncement = gkcVm::deleteAnnouncement
                        )
                        1 -> StudyMaterialsScreen(
                            strings = strings,
                            account = account,
                            materials = filteredMaterials,
                            downloadedIds = downloadedIds,
                            searchQuery = searchQuery,
                            classFilter = classFilter,
                            subjectFilter = subjectFilter,
                            typeFilter = typeFilter,
                            isBusy = isBusy,
                            showUploadSheetExternal = showUploadMaterialExternal,
                            onDismissUploadSheetExternal = { showUploadMaterialExternal = false },
                            onSearchChange = gkcVm::setSearchQuery,
                            onClassFilterChange = gkcVm::setClassFilter,
                            onSubjectFilterChange = gkcVm::setSubjectFilter,
                            onTypeFilterChange = gkcVm::setTypeFilter,
                            onToggleDownload = gkcVm::toggleDownloadMaterial,
                            onUploadMaterial = { title, desc, chapter, type, cls, board, subj, url, fName, fSize, preview, published ->
                                gkcVm.uploadStudyMaterial(
                                    title = title,
                                    description = desc,
                                    chapter = chapter,
                                    materialType = type,
                                    className = cls,
                                    board = board,
                                    subject = subj,
                                    fileUrl = url,
                                    fileName = fName,
                                    fileSizeLabel = fSize,
                                    contentPreview = preview,
                                    teacherName = account.fullName,
                                    published = published
                                )
                            },
                            onUpdateMaterial = { materialId, title, desc, chapter, type, cls, board, subj, url, fName, fSize, preview, published ->
                                gkcVm.updateStudyMaterial(
                                    materialId = materialId,
                                    title = title,
                                    description = desc,
                                    chapter = chapter,
                                    materialType = type,
                                    className = cls,
                                    board = board,
                                    subject = subj,
                                    fileUrl = url,
                                    fileName = fName,
                                    fileSizeLabel = fSize,
                                    contentPreview = preview,
                                    published = published
                                )
                            },
                            onTogglePublish = gkcVm::toggleStudyMaterialPublished,
                            onDeleteMaterial = gkcVm::deleteStudyMaterial
                        )
                        2 -> if (isTeacherOrAdmin) {
                            TeacherAcademicHubScreen(
                                account = account,
                                homeworkState = homeworkState,
                                homeworkSubmissionsState = homeworkSubmissionsState,
                                assignmentsState = assignmentsState,
                                submissionsState = submissionsState,
                                examsState = examsState,
                                examSubmissionsState = examSubmissionsState,
                                resultsState = resultsState,
                                onOpenCreateHomework = { showCreateHomework = true },
                                onDeleteHomework = gkcVm::deleteHomework,
                                onReviewHomework = { activeHomeworkToReview = it },
                                onOpenCreateAssignment = { showCreateAssignment = true },
                                onDeleteAssignment = gkcVm::deleteAssignment,
                                onGradeSubmission = { activeSubmissionToGrade = it },
                                onOpenCreateExam = { showCreateExam = true },
                                onToggleExamStatus = gkcVm::setExaminationStatus,
                                onDeleteExam = gkcVm::deleteExamination
                            )
                        } else {
                            StudentHomeworkScreen(
                                account = account,
                                homeworkState = homeworkState,
                                homeworkSubmissionsState = homeworkSubmissionsState,
                                assignmentsState = assignmentsState,
                                submissionsState = submissionsState,
                                onSubmitHomework = { activeHomeworkToSubmit = it },
                                onSubmitAssignment = { activeAssignmentToSubmit = it }
                            )
                        }
                        3 -> if (isTeacherOrAdmin) {
                            TeacherStudentsScreen(
                                allStudentsState = allStudentsState,
                                homeworkSubmissionsState = homeworkSubmissionsState,
                                submissionsState = submissionsState,
                                resultsState = resultsState,
                                onEditStudentProgress = { activeStudentToEdit = it }
                            )
                        } else {
                            StudentResultsScreen(
                                account = account,
                                studentProfile = (studentProfileState as? UiState.Success)?.data,
                                examsState = examsState,
                                resultsState = resultsState,
                                onTakeExam = { activeExamToTake = it }
                            )
                        }
                        else -> SettingsScreen(
                            strings = strings,
                            account = account,
                            isAdminIdentity = isAdminIdentity,
                            appSettings = appSettings,
                            language = language,
                            notificationsEnabled = notificationsEnabled,
                            isOnline = isOnline,
                            onLanguageChange = gkcVm::setLanguage,
                            onNotificationsToggle = gkcVm::setNotificationsEnabled,
                            onUpdateStudentProfile = { name, phone, cls, board, sec ->
                                gkcVm.registerOrUpdateStudent(name, phone, cls, board, sec)
                            },
                            onSwitchAdminRole = gkcVm::switchAdminRole,
                            onOpenCoachingFeatures = { subScreen = "features" },
                            onOpenCoachingLocation = { subScreen = "location" },
                            onOpenNoticeBoard = { subScreen = "notices" },
                            onOpenNotifications = { subScreen = "notifications" },
                            onOpenContactUs = { subScreen = "contact" },
                            onOpenAiAssistant = { subScreen = "ai" },
                            onOpenTeachersDirectory = { subScreen = "teachers" },
                            onOpenAdminConsole = { subScreen = "admin" },
                            onLogout = onLogout
                        )
                    }
                }
            }
        }
    }

    // Academic & Admin Modals
    if (showCreateHomework) {
        CreateHomeworkDialog(
            onDismiss = { showCreateHomework = false },
            onCreate = { title, desc, cls, board, subj, due, attachName, attachUrl ->
                gkcVm.createHomework(
                    title = title,
                    description = desc,
                    className = cls,
                    board = board,
                    subject = subj,
                    dueDateLabel = due,
                    attachmentName = attachName,
                    attachmentUrl = attachUrl,
                    teacherName = account.fullName
                )
                showCreateHomework = false
            }
        )
    }

    if (showCreateAssignment) {
        CreateAssignmentDialog(
            onDismiss = { showCreateAssignment = false },
            onCreate = { title, desc, cls, board, subj, due, marks, attachName, attachUrl ->
                gkcVm.createAssignment(
                    title = title,
                    description = desc,
                    className = cls,
                    board = board,
                    subject = subj,
                    dueDateLabel = due,
                    maxMarks = marks,
                    teacherName = account.fullName,
                    attachmentName = attachName,
                    attachmentUrl = attachUrl
                )
                showCreateAssignment = false
            }
        )
    }

    if (showCreateExam) {
        CreateExaminationDialog(
            onDismiss = { showCreateExam = false },
            onCreate = { title, subj, cls, board, dur, qs ->
                gkcVm.createExamination(title, subj, cls, board, dur, qs, account.fullName)
                showCreateExam = false
            }
        )
    }

    if (showCreateAnnouncement) {
        CreateAnnouncementDialog(
            onDismiss = { showCreateAnnouncement = false },
            onPublish = { title, msg, category, targetClass, targetBoard, priority, noticeDate, attachUrl, attachName, published ->
                gkcVm.publishAnnouncement(
                    title = title,
                    message = msg,
                    category = category,
                    targetClass = targetClass,
                    targetBoard = targetBoard,
                    priority = priority,
                    noticeDate = noticeDate,
                    attachmentUrl = attachUrl,
                    attachmentName = attachName,
                    published = published,
                    authorName = account.fullName,
                    authorRole = account.role
                )
                showCreateAnnouncement = false
            }
        )
    }

    if (showClassesSubjects) {
        ClassesSubjectsDialog(
            classes = classes,
            subjects = subjects,
            teacherName = account.fullName,
            onCreateClass = gkcVm::createClass,
            onDeleteClass = gkcVm::deleteClass,
            onCreateSubject = gkcVm::createSubject,
            onDeleteSubject = gkcVm::deleteSubject,
            onDismiss = { showClassesSubjects = false }
        )
    }

    if (showNotifications) {
        NotificationsDialog(
            notifications = notifications,
            onMarkRead = gkcVm::markNotificationRead,
            onMarkAllRead = gkcVm::markAllNotificationsRead,
            onOpenFullCenter = { subScreen = "notifications" },
            onDismiss = { showNotifications = false }
        )
    }

    if (showTeacherAiControls) {
        TeacherAiControlsDialog(
            aiConfig = effectiveAiConfig,
            allAiUsage = allAiUsage,
            onUpdateDisabledClasses = gkcVm::updateAiDisabledClasses,
            onDismiss = { showTeacherAiControls = false }
        )
    }

    if (showAdminConsole) {
        AdminConsoleDialog(
            whitelist = whitelist,
            students = allStudents,
            users = allUsers,
            appSettings = appSettings,
            adminSettings = adminSettings,
            aiConfig = effectiveAiConfig,
            allAiUsage = allAiUsage,
            onSaveWhitelistSlot = gkcVm::saveTeacherWhitelistSlot,
            onRemoveWhitelistSlot = gkcVm::removeTeacherWhitelistSlot,
            onSaveAdminAllowlist = gkcVm::saveAdminAllowlist,
            onSaveSettings = gkcVm::saveAppSettings,
            onSaveAiConfig = gkcVm::saveAiConfig,
            onDismiss = { showAdminConsole = false }
        )
    }

    activeHomeworkToSubmit?.let { hw ->
        SubmitHomeworkDialog(
            title = hw.title,
            instructions = hw.description,
            onDismiss = { activeHomeworkToSubmit = null },
            onSubmit = { ans, attachName, attachUrl ->
                gkcVm.submitHomework(
                    homework = hw,
                    studentName = account.fullName,
                    className = account.className,
                    board = account.board,
                    answerText = ans,
                    attachmentName = attachName,
                    attachmentUrl = attachUrl
                )
                activeHomeworkToSubmit = null
            }
        )
    }

    activeHomeworkToReview?.let { hwSub ->
        ReviewHomeworkDialog(
            submission = hwSub,
            onDismiss = { activeHomeworkToReview = null },
            onReview = { fb ->
                gkcVm.reviewHomeworkSubmission(hwSub.id, fb, account.fullName)
                activeHomeworkToReview = null
            }
        )
    }

    activeAssignmentToSubmit?.let { asg ->
        SubmitHomeworkDialog(
            title = asg.title,
            instructions = asg.description,
            onDismiss = { activeAssignmentToSubmit = null },
            onSubmit = { ans, attachName, attachUrl ->
                gkcVm.submitAssignment(
                    assignment = asg,
                    studentName = account.fullName,
                    className = account.className,
                    answerText = ans,
                    attachmentName = attachName,
                    attachmentUrl = attachUrl
                )
                activeAssignmentToSubmit = null
            }
        )
    }

    activeSubmissionToGrade?.let { sub ->
        GradeSubmissionDialog(
            submission = sub,
            onDismiss = { activeSubmissionToGrade = null },
            onGrade = { marks, fb ->
                gkcVm.gradeSubmission(sub.id, marks, fb, account.fullName)
                activeSubmissionToGrade = null
            }
        )
    }

    activeStudentToEdit?.let { st ->
        EditStudentProgressDialog(
            student = st,
            onDismiss = { activeStudentToEdit = null },
            onSave = { roll, att, avg, cls, board, sec ->
                gkcVm.updateStudentProgress(st.userId, roll, att, avg, cls, board, sec)
                activeStudentToEdit = null
            }
        )
    }

    activeExamToTake?.let { exam ->
        TakeExamDialog(
            exam = exam,
            onDismiss = { activeExamToTake = null },
            onSubmit = { answers ->
                gkcVm.submitExamAttempt(exam, account.fullName, answers) {
                    activeExamToTake = null
                }
            }
        )
    }
}
