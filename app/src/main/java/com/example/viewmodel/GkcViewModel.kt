package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminActivityLog
import com.example.data.AdminSettings
import com.example.data.AdmissionEnquiry
import com.example.data.AiConfig
import com.example.data.AiUsage
import com.example.data.Announcement
import com.example.data.AppSetting
import com.example.data.Assignment
import com.example.data.CoachingClass
import com.example.data.ExamQuestion
import com.example.data.ExamResult
import com.example.data.ExamSubmission
import com.example.data.Examination
import com.example.data.GkcRepository
import com.example.data.Homework
import com.example.data.HomeworkSubmission
import com.example.data.NetworkMonitor
import com.example.data.NotificationHistoryRecord
import com.example.data.NotificationItem
import com.example.data.PreferencesManager
import com.example.data.StudentProfile
import com.example.data.StudyMaterial
import com.example.data.SubjectItem
import com.example.data.Submission
import com.example.data.TeacherProfile
import com.example.data.TeacherWhitelist
import com.example.data.UserAccount
import com.example.data.UserRole
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

private data class RoleScope(
    val role: UserRole,
    val className: String,
    val board: String
)

@OptIn(ExperimentalCoroutinesApi::class)
class GkcViewModel(
    private val repository: GkcRepository,
    private val prefs: PreferencesManager,
    networkMonitor: NetworkMonitor,
    val currentUserId: String,
    defaultPortal: String = "student"
) : ViewModel() {

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _actionError = MutableStateFlow<String?>(null)
    val actionError: StateFlow<String?> = _actionError.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _portalVerified = MutableStateFlow(false)
    val portalVerified: StateFlow<Boolean> = _portalVerified.asStateFlow()

    private val _portalAuthError = MutableStateFlow<String?>(null)
    val portalAuthError: StateFlow<String?> = _portalAuthError.asStateFlow()

    private val _isAdminAllowlisted = MutableStateFlow(false)
    val isAdminAllowlisted: StateFlow<Boolean> = _isAdminAllowlisted.asStateFlow()

    private val _skippedStudentSetup = MutableStateFlow(false)
    val skippedStudentSetup: StateFlow<Boolean> = _skippedStudentSetup.asStateFlow()

    // Filters for Study Materials
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _classFilter = MutableStateFlow("All")
    val classFilter: StateFlow<String> = _classFilter.asStateFlow()

    private val _subjectFilter = MutableStateFlow("All")
    val subjectFilter: StateFlow<String> = _subjectFilter.asStateFlow()

    private val _typeFilter = MutableStateFlow("All")
    val typeFilter: StateFlow<String> = _typeFilter.asStateFlow()

    val isOnline: StateFlow<Boolean> = networkMonitor.isOnlineFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    val language: StateFlow<String> = prefs.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), "en")

    val downloadedIds: StateFlow<Set<String>> = prefs.downloadedMaterialIdsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    val notificationsEnabled: StateFlow<Boolean> = prefs.notificationsEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    val autoVoiceReply: StateFlow<Boolean> = prefs.autoVoiceReplyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val shownNotificationIds: StateFlow<Set<String>> = prefs.shownNotificationIdsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    private fun <T> Flow<T>.toUiStateFlow(tag: String, fallbackError: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "$tag stream failed", rootError)
                emit(UiState.Error(rootError.localizedMessage ?: fallbackError))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val userAccountState: StateFlow<UiState<UserAccount?>> =
        repository.observeUserAccount(currentUserId)
            .toUiStateFlow("UserAccount", "Failed to load account")

    private val currentRoleFlow: Flow<UserRole?> = userAccountState.map { state ->
        (state as? UiState.Success)?.data?.let { UserRole.fromRaw(it.role) }
    }.distinctUntilChanged()

    private val currentScopeFlow: Flow<RoleScope?> = userAccountState.map { state ->
        (state as? UiState.Success)?.data?.let {
            RoleScope(
                role = UserRole.fromRaw(it.role),
                className = it.className.ifBlank { "Class 10" },
                board = it.board.ifBlank { "CBSE" }
            )
        }
    }.distinctUntilChanged()

    val myStudentProfileState: StateFlow<UiState<StudentProfile?>> =
        currentRoleFlow.flatMapLatest { role ->
            if (role == UserRole.STUDENT) repository.observeMyStudentProfile(currentUserId)
            else flowOf(null)
        }.toUiStateFlow("MyStudentProfile", "Failed to load student profile")

    private val _extraPagedStudents = MutableStateFlow<List<StudentProfile>>(emptyList())
    private val _hasMoreStudents = MutableStateFlow(false)
    val hasMoreStudents: StateFlow<Boolean> = _hasMoreStudents.asStateFlow()
    private val _isLoadingMoreStudents = MutableStateFlow(false)
    val isLoadingMoreStudents: StateFlow<Boolean> = _isLoadingMoreStudents.asStateFlow()
    private var lastStudentCursor: DocumentSnapshot? = null
    private var studentPaginationBootstrapped = false

    private val firstPageStudentsState: StateFlow<UiState<List<StudentProfile>>> =
        currentRoleFlow.flatMapLatest { role ->
            if (role == UserRole.TEACHER || role == UserRole.ADMIN) {
                repository.observeAllStudents(pageLimit = STUDENTS_PAGE_SIZE.toLong())
            } else flowOf(emptyList())
        }.toUiStateFlow("AllStudents", "Failed to load students")

    val allStudentsState: StateFlow<UiState<List<StudentProfile>>> = combine(
        firstPageStudentsState,
        _extraPagedStudents
    ) { firstState, extra ->
        when (firstState) {
            is UiState.Success -> {
                if (!studentPaginationBootstrapped && firstState.data.size >= STUDENTS_PAGE_SIZE) {
                    _hasMoreStudents.value = true
                }
                val merged = LinkedHashMap<String, StudentProfile>()
                firstState.data.forEach { merged[it.userId] = it }
                extra.forEach { if (!merged.containsKey(it.userId)) merged[it.userId] = it }
                UiState.Success(merged.values.toList())
            }
            else -> firstState
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    fun loadMoreStudents() {
        if (_isLoadingMoreStudents.value) return
        viewModelScope.launch {
            _isLoadingMoreStudents.value = true
            try {
                // On first explicit load, prime cursor from the first page if not fetched yet
                val cursor = if (!studentPaginationBootstrapped && lastStudentCursor == null) {
                    val firstRes = repository.fetchStudentsPage(pageSize = STUDENTS_PAGE_SIZE, startAfterDoc = null)
                    val firstPage = firstRes.getOrNull()
                    if (firstPage == null) {
                        _actionError.value = firstRes.exceptionOrNull()?.localizedMessage ?: "Failed to load more students"
                        return@launch
                    }
                    studentPaginationBootstrapped = true
                    lastStudentCursor = firstPage.lastDocument
                    if (!firstPage.hasMore) {
                        _hasMoreStudents.value = false
                        return@launch
                    }
                    firstPage.lastDocument
                } else {
                    lastStudentCursor
                }
                val nextRes = repository.fetchStudentsPage(pageSize = STUDENTS_PAGE_SIZE, startAfterDoc = cursor)
                nextRes.onSuccess { page ->
                    lastStudentCursor = page.lastDocument
                    _hasMoreStudents.value = page.hasMore
                    if (page.students.isNotEmpty()) {
                        val existing = _extraPagedStudents.value.associateBy { it.userId }.toMutableMap()
                        page.students.forEach { existing[it.userId] = it }
                        _extraPagedStudents.value = existing.values.toList()
                    }
                }.onFailure { err ->
                    _actionError.value = err.localizedMessage ?: "Failed to load more students"
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isLoadingMoreStudents.value = false
            }
        }
    }

    val allUsersState: StateFlow<UiState<List<UserAccount>>> =
        currentRoleFlow.flatMapLatest { role ->
            if (role == UserRole.ADMIN) repository.observeAllUsers()
            else flowOf(emptyList())
        }.toUiStateFlow("AllUsers", "Failed to load users")

    val teacherWhitelistState: StateFlow<UiState<List<TeacherWhitelist>>> =
        currentRoleFlow.flatMapLatest { role ->
            if (role == UserRole.ADMIN) repository.observeTeacherWhitelist()
            else flowOf(emptyList())
        }.toUiStateFlow("Whitelist", "Failed to load teacher whitelist")

    val teachersState: StateFlow<UiState<List<TeacherProfile>>> =
        currentRoleFlow.flatMapLatest { role ->
            if (role != null) repository.observeTeachers() else flowOf(emptyList())
        }.toUiStateFlow("Teachers", "Failed to load teachers")

    val classesState: StateFlow<UiState<List<CoachingClass>>> =
        currentRoleFlow.flatMapLatest { role ->
            if (role != null) repository.observeClasses() else flowOf(emptyList())
        }.toUiStateFlow("Classes", "Failed to load classes")

    val subjectsState: StateFlow<UiState<List<SubjectItem>>> =
        currentRoleFlow.flatMapLatest { role ->
            if (role != null) repository.observeSubjects() else flowOf(emptyList())
        }.toUiStateFlow("Subjects", "Failed to load subjects")

    val studyMaterialsState: StateFlow<UiState<List<StudyMaterial>>> =
        currentScopeFlow.flatMapLatest { scope ->
            if (scope != null) {
                repository.observeStudyMaterials(
                    isTeacherOrAdmin = scope.role != UserRole.STUDENT,
                    studentClass = scope.className,
                    studentBoard = scope.board
                )
            } else {
                flowOf(emptyList())
            }
        }.toUiStateFlow("StudyMaterials", "Failed to load study materials")

    val filteredMaterialsState: StateFlow<List<StudyMaterial>> = combine(
        studyMaterialsState,
        userAccountState,
        _searchQuery,
        _classFilter,
        _subjectFilter,
        _typeFilter
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val matState = values[0] as UiState<List<StudyMaterial>>
        @Suppress("UNCHECKED_CAST")
        val accState = values[1] as UiState<UserAccount?>
        val query = values[2] as String
        val classF = values[3] as String
        val subjectF = values[4] as String
        val typeF = values[5] as String

        val list = (matState as? UiState.Success)?.data ?: emptyList()
        val account = (accState as? UiState.Success)?.data
        val isStudent = UserRole.fromRaw(account?.role) == UserRole.STUDENT

        list.filter { item ->
            val studentClass = account?.className
            val studentBoard = account?.board
            val roleAllowed = if (isStudent && !studentClass.isNullOrBlank()) {
                val classOk = item.className.equals(studentClass, ignoreCase = true) ||
                    item.className.equals("All", ignoreCase = true)
                val boardOk = item.board.equals(studentBoard, ignoreCase = true) ||
                    item.board.equals("BOTH", ignoreCase = true) ||
                    item.board.equals("ALL", ignoreCase = true)
                item.published && classOk && boardOk
            } else true
            val matchesClass = classF == "All" || item.className.equals(classF, ignoreCase = true)
            val matchesSubject = subjectF == "All" || item.subject.equals(subjectF, ignoreCase = true)
            val matchesType = typeF == "All" || item.materialType.equals(typeF, ignoreCase = true)
            val matchesQuery = query.isBlank() ||
                item.title.contains(query, ignoreCase = true) ||
                item.chapter.contains(query, ignoreCase = true) ||
                item.subject.contains(query, ignoreCase = true) ||
                item.description.contains(query, ignoreCase = true)
            roleAllowed && matchesClass && matchesSubject && matchesType && matchesQuery
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val homeworkState: StateFlow<UiState<List<Homework>>> =
        currentScopeFlow.flatMapLatest { scope ->
            if (scope != null) {
                repository.observeHomework(
                    isTeacherOrAdmin = scope.role != UserRole.STUDENT,
                    studentClass = scope.className,
                    studentBoard = scope.board
                )
            } else flowOf(emptyList())
        }.toUiStateFlow("Homework", "Failed to load homework")

    val homeworkSubmissionsState: StateFlow<UiState<List<HomeworkSubmission>>> =
        currentRoleFlow.flatMapLatest { role ->
            if (role != null) {
                repository.observeHomeworkSubmissions(currentUserId, isTeacherOrAdmin = role != UserRole.STUDENT)
            } else flowOf(emptyList())
        }.toUiStateFlow("HomeworkSubmissions", "Failed to load homework submissions")

    val assignmentsState: StateFlow<UiState<List<Assignment>>> =
        currentScopeFlow.flatMapLatest { scope ->
            if (scope != null) {
                repository.observeAssignments(
                    isTeacherOrAdmin = scope.role != UserRole.STUDENT,
                    studentClass = scope.className,
                    studentBoard = scope.board
                )
            } else flowOf(emptyList())
        }.toUiStateFlow("Assignments", "Failed to load assignments")

    val submissionsState: StateFlow<UiState<List<Submission>>> =
        currentRoleFlow.flatMapLatest { role ->
            if (role != null) {
                repository.observeSubmissions(currentUserId, isTeacherOrAdmin = role != UserRole.STUDENT)
            } else flowOf(emptyList())
        }.toUiStateFlow("Submissions", "Failed to load submissions")

    val examinationsState: StateFlow<UiState<List<Examination>>> =
        currentScopeFlow.flatMapLatest { scope ->
            if (scope != null) {
                repository.observeExaminations(
                    isTeacherOrAdmin = scope.role != UserRole.STUDENT,
                    studentClass = scope.className,
                    studentBoard = scope.board
                )
            } else flowOf(emptyList())
        }.toUiStateFlow("Examinations", "Failed to load examinations")

    val examSubmissionsState: StateFlow<UiState<List<ExamSubmission>>> =
        currentRoleFlow.flatMapLatest { role ->
            if (role != null) {
                repository.observeExamSubmissions(currentUserId, isTeacherOrAdmin = role != UserRole.STUDENT)
            } else flowOf(emptyList())
        }.toUiStateFlow("ExamSubmissions", "Failed to load exam submissions")

    val resultsState: StateFlow<UiState<List<ExamResult>>> =
        currentRoleFlow.flatMapLatest { role ->
            if (role != null) {
                repository.observeResults(currentUserId, isTeacherOrAdmin = role != UserRole.STUDENT)
            } else flowOf(emptyList())
        }.toUiStateFlow("Results", "Failed to load exam results")

    val announcementsState: StateFlow<UiState<List<Announcement>>> =
        currentScopeFlow.flatMapLatest { scope ->
            if (scope != null) {
                repository.observeAnnouncements(
                    isTeacherOrAdmin = scope.role != UserRole.STUDENT,
                    studentClass = scope.className,
                    studentBoard = scope.board
                )
            } else flowOf(emptyList())
        }.toUiStateFlow("Announcements", "Failed to load announcements")

    val notificationsState: StateFlow<UiState<List<NotificationItem>>> =
        currentRoleFlow.flatMapLatest { role ->
            if (role != null) repository.observeNotifications(currentUserId) else flowOf(emptyList())
        }.toUiStateFlow("Notifications", "Failed to load notifications")

    val unreadNotificationCount: StateFlow<Int> = notificationsState.map { state ->
        (state as? UiState.Success)?.data?.count { !it.read } ?: 0
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    val notificationHistoryState: StateFlow<UiState<List<NotificationHistoryRecord>>> =
        currentRoleFlow.flatMapLatest { role ->
            if (role == UserRole.TEACHER || role == UserRole.ADMIN) repository.observeNotificationHistory()
            else flowOf(emptyList())
        }.toUiStateFlow("NotificationHistory", "Failed to load notification history")

    val admissionEnquiriesState: StateFlow<UiState<List<AdmissionEnquiry>>> =
        currentRoleFlow.flatMapLatest { role ->
            if (role != null) {
                repository.observeAdmissionEnquiries(currentUserId, isTeacherOrAdmin = role != UserRole.STUDENT)
            } else flowOf(emptyList())
        }.toUiStateFlow("AdmissionEnquiries", "Failed to load admission enquiries")

    val appSettingsState: StateFlow<UiState<AppSetting>> =
        currentRoleFlow.flatMapLatest { role ->
            if (role != null) repository.observeAppSettings() else flowOf(AppSetting())
        }.toUiStateFlow("AppSettings", "Failed to load institute settings")

    val adminSettingsState: StateFlow<UiState<AdminSettings>> =
        currentRoleFlow.flatMapLatest { role ->
            if (role == UserRole.ADMIN) repository.observeAdminSettings() else flowOf(AdminSettings())
        }.toUiStateFlow("AdminSettings", "Failed to load admin settings")

    val adminActivityLogsState: StateFlow<UiState<List<AdminActivityLog>>> =
        currentRoleFlow.flatMapLatest { role ->
            if (role == UserRole.ADMIN) repository.observeAdminActivityLogs() else flowOf(emptyList())
        }.toUiStateFlow("AdminActivityLogs", "Failed to load admin activity logs")

    val aiConfigState: StateFlow<UiState<AiConfig>> =
        currentRoleFlow.flatMapLatest { role ->
            if (role != null) repository.observeAiConfig() else flowOf(AiConfig())
        }.toUiStateFlow("AiConfig", "Failed to load GKC AI settings")

    val allAiUsageState: StateFlow<UiState<List<AiUsage>>> =
        currentRoleFlow.flatMapLatest { role ->
            if (role == UserRole.TEACHER || role == UserRole.ADMIN) repository.observeAllAiUsage()
            else flowOf(emptyList())
        }.toUiStateFlow("AiUsage", "Failed to load AI usage stats")

    init {
        viewModelScope.launch {
            _isAdminAllowlisted.value = repository.isCurrentUserAdminAllowlisted()
            repository.resolvePortalLogin(selectedPortal = defaultPortal)
                .onSuccess {
                    _portalVerified.value = true
                }
                .onFailure { err ->
                    _portalAuthError.value = err.localizedMessage
                        ?: "Authentication failed for $defaultPortal portal."
                }
        }
    }

    fun skipStudentProfilePrompt() {
        _skippedStudentSetup.value = true
    }

    fun clearFeedback() {
        _actionMessage.value = null
        _actionError.value = null
    }

    fun setSearchQuery(q: String) { _searchQuery.value = q }
    fun setClassFilter(c: String) { _classFilter.value = c }
    fun setSubjectFilter(s: String) { _subjectFilter.value = s }
    fun setTypeFilter(t: String) { _typeFilter.value = t }

    fun setLanguage(lang: String) {
        viewModelScope.launch {
            prefs.setLanguage(lang)
            repository.updatePreferredLanguage(lang)
        }
    }

    fun setNotificationsEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setNotificationsEnabled(enabled) }
    }

    fun setAutoVoiceReply(enabled: Boolean) {
        viewModelScope.launch { prefs.setAutoVoiceReply(enabled) }
    }

    fun toggleDownloadMaterial(materialId: String) {
        viewModelScope.launch {
            if (downloadedIds.value.contains(materialId)) {
                prefs.removeDownloadedMaterial(materialId)
                _actionMessage.value = "Removed from saved downloads"
            } else {
                prefs.markMaterialDownloaded(materialId)
                _actionMessage.value = "Saved to Study Library"
            }
        }
    }

    private fun runAction(successMessage: String, block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            _isBusy.value = true
            _actionError.value = null
            try {
                val res = block()
                res.onSuccess {
                    _actionMessage.value = successMessage
                }.onFailure { e ->
                    _actionError.value = e.localizedMessage ?: "Operation failed"
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun registerOrUpdateStudent(
        fullName: String,
        mobileNumber: String,
        className: String,
        board: String,
        section: String,
        parentContact: String = ""
    ) = runAction("Student profile saved") {
        repository.registerOrUpdateStudent(
            fullName = fullName,
            mobileNumber = mobileNumber,
            className = className,
            board = board,
            section = section,
            parentContact = parentContact,
            preferredLanguage = language.value
        )
    }

    fun claimTeacherSlot() = runAction("Authorized teacher verified!") {
        repository.claimAuthorizedTeacherSlot()
    }

    fun switchAdminRole(targetRole: String) = runAction(
        if (targetRole == "teacher") "Switched to Teacher 1 role" else "Switched to Administrator role"
    ) {
        repository.switchAdminBetweenAdminAndTeacherRole(targetRole)
    }

    private fun actorName(): String =
        (userAccountState.value as? UiState.Success)?.data?.fullName?.ifBlank { "GKC Admin" } ?: "GKC Admin"

    fun saveTeacherWhitelistSlot(
        slotId: String,
        teacherEmail: String,
        teacherUid: String,
        teacherPhone: String,
        fullName: String,
        subject: String,
        qualification: String,
        designation: String,
        status: String,
        active: Boolean,
        permissions: List<String> = emptyList()
    ) = runAction("Whitelist slot $slotId updated") {
        repository.saveTeacherWhitelistSlot(
            slotId, teacherEmail, teacherUid, teacherPhone, fullName, subject, qualification, designation, status, active, permissions
        ).also { res ->
            if (res.isSuccess) {
                repository.logAdminActionBestEffort(
                    "TEACHER_SLOT_SAVED", "teacher_whitelist", slotId,
                    "Updated $slotId ($fullName) status=$status active=$active", actorName()
                )
            }
        }
    }

    fun setTeacherAccessActive(slotId: String, teacherUid: String?, active: Boolean) =
        runAction(if (active) "Teacher access activated" else "Teacher access deactivated") {
            repository.setTeacherAccessActive(slotId, teacherUid, active).also { res ->
                if (res.isSuccess) {
                    repository.logAdminActionBestEffort(
                        if (active) "TEACHER_ACTIVATED" else "TEACHER_DEACTIVATED",
                        "teacher_whitelist", slotId,
                        "${if (active) "Activated" else "Deactivated"} teacher access for $slotId", actorName()
                    )
                }
            }
        }

    fun revokeTeacherAccess(slotId: String, teacherUid: String?) =
        runAction("Teacher access revoked") {
            repository.revokeTeacherAccess(slotId, teacherUid).also { res ->
                if (res.isSuccess) {
                    repository.logAdminActionBestEffort(
                        "TEACHER_REVOKED", "teacher_whitelist", slotId,
                        "Revoked teacher access and removed whitelist $slotId", actorName()
                    )
                }
            }
        }

    fun setStudentActive(studentUid: String, studentName: String, active: Boolean) =
        runAction(if (active) "Student activated" else "Student deactivated") {
            repository.setStudentActive(studentUid, active).also { res ->
                if (res.isSuccess) {
                    repository.logAdminActionBestEffort(
                        if (active) "STUDENT_ACTIVATED" else "STUDENT_DEACTIVATED",
                        "students", studentUid,
                        "${if (active) "Activated" else "Deactivated"} student account: $studentName", actorName()
                    )
                }
            }
        }

    fun adminUpdateStudentProfile(
        studentUid: String,
        fullName: String,
        className: String,
        board: String,
        section: String,
        rollNumber: String,
        mobileNumber: String,
        parentContact: String
    ) = runAction("Student profile updated") {
        repository.adminUpdateStudentProfile(
            studentUid, fullName, className, board, section, rollNumber, mobileNumber, parentContact
        ).also { res ->
            if (res.isSuccess) {
                repository.logAdminActionBestEffort(
                    "STUDENT_UPDATED", "students", studentUid,
                    "Updated profile for $fullName ($className $board-$section)", actorName()
                )
            }
        }
    }

    fun setHomeworkPublished(homeworkId: String, published: Boolean) =
        runAction(if (published) "Homework published" else "Homework unpublished") {
            repository.setHomeworkPublished(homeworkId, published).also { res ->
                if (res.isSuccess) {
                    repository.logAdminActionBestEffort(
                        if (published) "HOMEWORK_PUBLISHED" else "HOMEWORK_UNPUBLISHED",
                        "homework", homeworkId,
                        "${if (published) "Published" else "Unpublished"} homework $homeworkId", actorName()
                    )
                }
            }
        }

    fun setAssignmentPublished(assignmentId: String, published: Boolean) =
        runAction(if (published) "Assignment published" else "Assignment unpublished") {
            repository.setAssignmentPublished(assignmentId, published).also { res ->
                if (res.isSuccess) {
                    repository.logAdminActionBestEffort(
                        if (published) "ASSIGNMENT_PUBLISHED" else "ASSIGNMENT_UNPUBLISHED",
                        "assignments", assignmentId,
                        "${if (published) "Published" else "Unpublished"} assignment $assignmentId", actorName()
                    )
                }
            }
        }

    fun saveAdminAllowlist(
        adminEmails: List<String>,
        adminUids: List<String>
    ) = runAction("Administrator allowlist updated") {
        repository.saveAdminAllowlist(adminEmails, adminUids).also { res ->
            if (res.isSuccess) {
                repository.logAdminActionBestEffort(
                    "ADMIN_ALLOWLIST_UPDATED", "admin_settings", "main",
                    "Updated Admin allowlist (${adminEmails.size} email(s), ${adminUids.size} UID(s))", actorName()
                )
            }
        }
    }

    fun removeTeacherWhitelistSlot(slotId: String) = runAction("Slot removed") {
        repository.removeTeacherWhitelistSlot(slotId).also { res ->
            if (res.isSuccess) {
                repository.logAdminActionBestEffort(
                    "TEACHER_SLOT_REMOVED", "teacher_whitelist", slotId,
                    "Removed whitelist slot $slotId", actorName()
                )
            }
        }
    }

    fun updateTeacherProfile(
        teacherUid: String,
        fullName: String,
        qualification: String,
        subject: String,
        designation: String,
        mobileNumber: String,
        email: String,
        bio: String,
        photoUrl: String?
    ) = runAction("Teacher profile updated") {
        repository.updateTeacherProfile(
            teacherUid, fullName, qualification, subject, designation, mobileNumber, email, bio, photoUrl
        )
    }

    fun setTeacherPublished(teacherUid: String, published: Boolean) =
        runAction(if (published) "Teacher published to directory" else "Teacher hidden from students") {
            repository.setTeacherPublished(teacherUid, published)
        }

    fun updateStudentProgress(
        studentUid: String,
        rollNumber: String,
        attendancePercent: Long,
        averageScore: Long,
        className: String,
        board: String,
        section: String
    ) = runAction("Student progress updated") {
        repository.updateStudentProgress(
            studentUid, rollNumber, attendancePercent, averageScore, className, board, section
        )
    }

    fun createClass(name: String, board: String, section: String, schedule: String, description: String) =
        runAction("Class added") { repository.createClass(name, board, section, schedule, description) }

    fun deleteClass(classId: String) = runAction("Class deleted") { repository.deleteClass(classId) }

    fun createSubject(name: String, className: String, board: String, teacherName: String) =
        runAction("Subject added") { repository.createSubject(name, className, board, teacherName) }

    fun deleteSubject(subjectId: String) = runAction("Subject deleted") { repository.deleteSubject(subjectId) }

    fun uploadStudyMaterial(
        title: String,
        description: String,
        chapter: String = "",
        materialType: String,
        className: String,
        board: String,
        subject: String,
        fileUrl: String,
        fileName: String,
        fileSizeLabel: String,
        contentPreview: String,
        teacherName: String,
        published: Boolean = true
    ) = runAction(if (published) "Study material published" else "Saved as draft") {
        repository.createStudyMaterial(
            title = title,
            description = description,
            chapter = chapter,
            materialType = materialType,
            className = className,
            board = board,
            subject = subject,
            fileUrl = fileUrl,
            fileName = fileName,
            fileSizeLabel = fileSizeLabel,
            contentPreview = contentPreview,
            teacherName = teacherName,
            published = published
        )
    }

    fun updateStudyMaterial(
        materialId: String,
        title: String,
        description: String,
        chapter: String,
        materialType: String,
        className: String,
        board: String,
        subject: String,
        fileUrl: String,
        fileName: String,
        fileSizeLabel: String,
        contentPreview: String,
        published: Boolean
    ) = runAction("Study material updated") {
        repository.updateStudyMaterial(
            materialId, title, description, chapter, materialType, className, board, subject,
            fileUrl, fileName, fileSizeLabel, contentPreview, published
        )
    }

    fun toggleStudyMaterialPublished(materialId: String, published: Boolean) =
        runAction(if (published) "Material published" else "Material unpublished") {
            repository.setStudyMaterialPublished(materialId, published)
        }

    fun deleteStudyMaterial(materialId: String) =
        runAction("Study material deleted") { repository.deleteStudyMaterial(materialId) }

    fun createHomework(
        title: String,
        description: String,
        className: String,
        board: String,
        subject: String,
        dueDateLabel: String,
        attachmentName: String,
        attachmentUrl: String,
        teacherName: String,
        published: Boolean = true
    ) = runAction("Homework created") {
        repository.createHomework(
            title, description, className, board, subject, dueDateLabel,
            attachmentName, attachmentUrl, teacherName, published
        )
    }

    fun deleteHomework(homeworkId: String) =
        runAction("Homework deleted") { repository.deleteHomework(homeworkId) }

    fun submitHomework(
        homework: Homework,
        studentName: String,
        className: String,
        board: String,
        answerText: String,
        attachmentName: String = "",
        attachmentUrl: String = ""
    ) = runAction("Homework submitted successfully") {
        repository.submitHomework(homework, studentName, className, board, answerText, attachmentName, attachmentUrl)
    }

    fun reviewHomeworkSubmission(
        submissionId: String,
        feedback: String,
        reviewerName: String
    ) = runAction("Homework marked as reviewed") {
        repository.reviewHomeworkSubmission(submissionId, feedback, reviewerName)
    }

    fun createAssignment(
        title: String,
        description: String,
        className: String,
        board: String,
        subject: String,
        dueDateLabel: String,
        maxMarks: Long,
        teacherName: String,
        attachmentName: String = "",
        attachmentUrl: String = "",
        published: Boolean = true
    ) = runAction("Assignment created") {
        repository.createAssignment(
            title, description, className, board, subject, dueDateLabel, maxMarks,
            teacherName, attachmentName, attachmentUrl, published
        )
    }

    fun deleteAssignment(assignmentId: String) =
        runAction("Assignment deleted") { repository.deleteAssignment(assignmentId) }

    fun submitAssignment(
        assignment: Assignment,
        studentName: String,
        className: String,
        answerText: String,
        attachmentName: String = "",
        attachmentUrl: String = ""
    ) = runAction("Assignment submitted successfully") {
        repository.submitAssignment(assignment, studentName, className, answerText, attachmentName, attachmentUrl)
    }

    fun gradeSubmission(
        submissionId: String,
        marksObtained: Long,
        feedback: String,
        graderName: String
    ) = runAction("Submission graded") {
        repository.gradeSubmission(submissionId, marksObtained, feedback, graderName)
    }

    fun createExamination(
        title: String,
        subject: String,
        className: String,
        board: String,
        durationMinutes: Long,
        questions: List<ExamQuestion>,
        teacherName: String,
        published: Boolean = true,
        resultsPublished: Boolean = true
    ) = runAction("Online test created") {
        repository.createExamination(
            title, subject, className, board, durationMinutes, questions, teacherName, published, resultsPublished
        )
    }

    fun setExaminationStatus(
        examId: String,
        published: Boolean,
        closed: Boolean,
        resultsPublished: Boolean
    ) = runAction("Test status updated") {
        repository.setExaminationStatus(examId, published, closed, resultsPublished)
    }

    fun deleteExamination(examId: String) =
        runAction("Test deleted") { repository.deleteExamination(examId) }

    fun submitExamAttempt(
        exam: Examination,
        studentName: String,
        selectedAnswers: Map<Int, Int>,
        onResult: (ExamResult) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                repository.submitExamAttempt(exam, studentName, selectedAnswers)
                    .onSuccess { res ->
                        repository.createSelfNotification(
                            title = "Exam Result: ${exam.title}",
                            body = "You scored ${res.score}/${res.totalMarks} (${res.percentage}%)",
                            category = "EXAM"
                        )
                        _actionMessage.value = "Test submitted! Score: ${res.score}/${res.totalMarks}"
                        onResult(res)
                    }
                    .onFailure { e ->
                        _actionError.value = e.localizedMessage ?: "Failed to submit test"
                    }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun publishAnnouncement(
        title: String,
        message: String,
        category: String = "GENERAL",
        targetClass: String,
        targetBoard: String = "ALL",
        priority: String,
        noticeDate: String = "",
        attachmentUrl: String = "",
        attachmentName: String = "",
        published: Boolean = true,
        authorName: String,
        authorRole: String
    ) = runAction(if (published) "Notice published" else "Notice saved as draft") {
        repository.publishAnnouncement(
            title, message, category, targetClass, targetBoard, priority,
            noticeDate, attachmentUrl, attachmentName, published, authorName, authorRole
        )
    }

    fun updateAnnouncement(
        id: String,
        title: String,
        message: String,
        category: String,
        targetClass: String,
        targetBoard: String,
        priority: String,
        noticeDate: String,
        attachmentUrl: String,
        attachmentName: String,
        published: Boolean
    ) = runAction("Notice updated") {
        repository.updateAnnouncement(
            id, title, message, category, targetClass, targetBoard, priority,
            noticeDate, attachmentUrl, attachmentName, published
        ).also { res ->
            if (res.isSuccess) {
                repository.logAdminActionBestEffort(
                    "NOTICE_UPDATED", "announcements", id,
                    "Updated notice: $title ($targetClass/$targetBoard)", actorName()
                )
            }
        }
    }

    fun toggleAnnouncementPublished(id: String, published: Boolean) =
        runAction(if (published) "Notice published" else "Notice unpublished") {
            repository.toggleAnnouncementPublished(id, published).also { res ->
                if (res.isSuccess) {
                    repository.logAdminActionBestEffort(
                        if (published) "NOTICE_PUBLISHED" else "NOTICE_UNPUBLISHED",
                        "announcements", id,
                        "${if (published) "Published" else "Unpublished"} notice $id", actorName()
                    )
                }
            }
        }

    fun deleteAnnouncement(id: String) =
        runAction("Notice deleted") {
            repository.deleteAnnouncement(id).also { res ->
                if (res.isSuccess) {
                    repository.logAdminActionBestEffort(
                        "NOTICE_DELETED", "announcements", id,
                        "Deleted notice $id", actorName()
                    )
                }
            }
        }

    fun markNotificationRead(id: String) {
        viewModelScope.launch {
            repository.markNotificationRead(id)
        }
    }

    fun markAllNotificationsRead(ids: List<String>) {
        if (ids.isEmpty()) return
        runAction("All notifications marked as read") {
            repository.markAllNotificationsRead(ids)
        }
    }

    fun recordShownNotificationId(id: String) {
        viewModelScope.launch { prefs.recordShownNotificationId(id) }
    }

    fun sendTargetedNotification(
        title: String,
        message: String,
        category: String,
        targetAudience: String,
        targetClass: String,
        targetBoard: String,
        targetRoute: String = "",
        senderName: String,
        senderRole: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            _actionError.value = null
            try {
                repository.sendTargetedNotification(
                    title = title,
                    message = message,
                    category = category,
                    targetAudience = targetAudience,
                    targetClass = targetClass,
                    targetBoard = targetBoard,
                    targetRoute = targetRoute,
                    senderName = senderName,
                    senderRole = senderRole
                ).onSuccess { count ->
                    _actionMessage.value = "Notification saved for $count recipient(s)."
                }.onFailure { e ->
                    _actionError.value = e.localizedMessage ?: "Failed to send notification"
                }
            } catch (e: CancellationException) {
                throw e
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun submitAdmissionEnquiry(
        studentName: String,
        parentName: String,
        contactNumber: String,
        className: String,
        board: String,
        message: String
    ) = runAction("Admission enquiry submitted! We will contact you soon.") {
        repository.submitAdmissionEnquiry(studentName, parentName, contactNumber, className, board, message)
    }

    fun updateAdmissionEnquiryStatus(enquiryId: String, status: String) =
        runAction("Enquiry marked as $status") {
            repository.updateAdmissionEnquiryStatus(enquiryId, status)
        }

    fun syncFcmToken(context: Context, role: String, className: String, board: String) {
        viewModelScope.launch {
            repository.syncFcmToken(context, role, className, board)
        }
    }

    fun saveAppSettings(
        instituteName: String,
        tagline: String,
        address: String,
        contactPhone: String,
        contactEmail: String,
        weeklyTestSchedule: String,
        officeHours: String = "Mon–Sat, 7:00 AM – 7:00 PM",
        locationVerified: Boolean = false,
        admissionOpen: Boolean = true,
        defaultLanguage: String,
        appName: String = "GKC PARIWAR",
        logoUrl: String = "",
        aboutText: String = "",
        admissionInfo: String = "",
        importantNotice: String = ""
    ) = runAction("Institute settings updated") {
        repository.saveAppSettings(
            instituteName, tagline, address, contactPhone, contactEmail,
            weeklyTestSchedule, officeHours, locationVerified, admissionOpen, defaultLanguage,
            appName, logoUrl, aboutText, admissionInfo, importantNotice
        ).also { res ->
            if (res.isSuccess) {
                repository.logAdminActionBestEffort(
                    "SETTINGS_UPDATED", "app_settings", "main",
                    "Updated app settings for $instituteName ($appName)", actorName()
                )
            }
        }
    }

    fun saveAiConfig(
        enabled: Boolean,
        disabledClasses: List<String>,
        activeModel: String,
        fallbackModel: String,
        dailyLimitPerUser: Long,
        allowImageInput: Boolean,
        allowPdfInput: Boolean
    ) = runAction("GKC AI TEACHER settings updated") {
        repository.saveAiConfig(
            enabled = enabled,
            disabledClasses = disabledClasses,
            activeModel = activeModel,
            fallbackModel = fallbackModel,
            dailyLimitPerUser = dailyLimitPerUser,
            allowImageInput = allowImageInput,
            allowPdfInput = allowPdfInput
        )
    }

    fun updateAiDisabledClasses(disabledClasses: List<String>) =
        runAction("Class AI access updated") {
            repository.updateAiDisabledClasses(disabledClasses)
        }

    private companion object {
        const val TAG = "GkcVM"
        const val STOP_TIMEOUT_MS = 5000L
        const val STUDENTS_PAGE_SIZE = 25
    }
}
