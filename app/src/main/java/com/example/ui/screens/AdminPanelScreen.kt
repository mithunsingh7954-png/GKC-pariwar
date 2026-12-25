package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AdminActivityLog
import com.example.data.AdminSettings
import com.example.data.AiConfig
import com.example.data.AiUsage
import com.example.data.Announcement
import com.example.data.AppSetting
import com.example.data.Assignment
import com.example.data.CoachingCatalog
import com.example.data.ExamResult
import com.example.data.Examination
import com.example.data.Homework
import com.example.data.HomeworkSubmission
import com.example.data.NotificationHistoryRecord
import com.example.data.StudentProfile
import com.example.data.StudyMaterial
import com.example.data.Submission
import com.example.data.TeacherProfile
import com.example.data.TeacherWhitelist
import com.example.data.UserAccount
import com.example.data.UserRole
import com.example.ui.theme.GkcGold
import com.example.ui.theme.GkcGoldContainer
import com.example.ui.theme.GkcNavy
import com.example.ui.theme.GkcTealSuccess
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun formatAdminDate(seconds: Long?): String {
    if (seconds == null || seconds <= 0L) return "Recent"
    return runCatching {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(seconds * 1000L))
    }.getOrDefault("Recent")
}

internal fun formatAdminDateShort(seconds: Long?): String {
    if (seconds == null || seconds <= 0L) return "—"
    return runCatching {
        SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(Date(seconds * 1000L))
    }.getOrDefault("—")
}

private data class AdminTabItem(val label: String, val icon: ImageVector, val testTag: String)

private val adminTabs = listOf(
    AdminTabItem("Overview", Icons.Filled.AdminPanelSettings, "admin_tab_overview"),
    AdminTabItem("Teachers", Icons.Filled.School, "admin_tab_teachers"),
    AdminTabItem("Students", Icons.Filled.People, "admin_tab_students"),
    AdminTabItem("Materials", Icons.Filled.MenuBook, "admin_tab_materials"),
    AdminTabItem("Academics", Icons.Filled.TaskAlt, "admin_tab_academics"),
    AdminTabItem("Notices", Icons.Filled.Campaign, "admin_tab_notices"),
    AdminTabItem("Settings", Icons.Filled.Settings, "admin_tab_settings"),
    AdminTabItem("Reports", Icons.Filled.Assessment, "admin_tab_reports")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPanelScreen(
    account: UserAccount,
    isAdminAllowlisted: Boolean,
    whitelist: List<TeacherWhitelist>,
    teachers: List<TeacherProfile>,
    students: List<StudentProfile>,
    users: List<UserAccount>,
    materials: List<StudyMaterial>,
    homeworkList: List<Homework>,
    homeworkSubmissions: List<HomeworkSubmission>,
    assignments: List<Assignment>,
    assignmentSubmissions: List<Submission>,
    examinations: List<Examination>,
    results: List<ExamResult>,
    announcements: List<Announcement>,
    notificationHistory: List<NotificationHistoryRecord>,
    activityLogs: List<AdminActivityLog>,
    appSettings: AppSetting,
    adminSettings: AdminSettings,
    aiConfig: AiConfig,
    allAiUsage: List<AiUsage>,
    onSaveWhitelistSlot: (
        slotId: String, email: String, uid: String, phone: String, name: String,
        subj: String, qual: String, desig: String, status: String, active: Boolean,
        permissions: List<String>
    ) -> Unit,
    onSetTeacherAccessActive: (slotId: String, teacherUid: String?, active: Boolean) -> Unit,
    onRevokeTeacherAccess: (slotId: String, teacherUid: String?) -> Unit,
    onSaveAdminAllowlist: (emails: List<String>, uids: List<String>) -> Unit,
    onSetStudentActive: (studentUid: String, studentName: String, active: Boolean) -> Unit,
    onAdminUpdateStudent: (
        studentUid: String, fullName: String, className: String, board: String,
        section: String, rollNumber: String, mobileNumber: String, parentContact: String
    ) -> Unit,
    onSetMaterialPublished: (materialId: String, published: Boolean) -> Unit,
    onDeleteMaterial: (materialId: String) -> Unit,
    onEditMaterial: (StudyMaterial) -> Unit,
    onSetHomeworkPublished: (homeworkId: String, published: Boolean) -> Unit,
    onDeleteHomework: (homeworkId: String) -> Unit,
    onSetAssignmentPublished: (assignmentId: String, published: Boolean) -> Unit,
    onDeleteAssignment: (assignmentId: String) -> Unit,
    onSetExamStatus: (examId: String, published: Boolean, closed: Boolean, resultsPublished: Boolean) -> Unit,
    onDeleteExam: (examId: String) -> Unit,
    onOpenCreateNotice: () -> Unit,
    onUpdateNotice: (
        id: String, title: String, message: String, category: String,
        targetClass: String, targetBoard: String, priority: String,
        noticeDate: String, attachmentUrl: String, attachmentName: String, published: Boolean
    ) -> Unit,
    onToggleNoticePublished: (id: String, published: Boolean) -> Unit,
    onDeleteNotice: (id: String) -> Unit,
    onSaveSettings: (
        instituteName: String, tagline: String, address: String, phone: String, email: String,
        schedule: String, officeHours: String, locationVerified: Boolean, admissionOpen: Boolean,
        lang: String, appName: String, logoUrl: String, aboutText: String,
        admissionInfo: String, importantNotice: String
    ) -> Unit,
    onSaveAiConfig: (
        enabled: Boolean, disabledClasses: List<String>, activeModel: String,
        fallbackModel: String, dailyLimit: Long, allowImages: Boolean, allowPdf: Boolean
    ) -> Unit,
    hasMoreStudents: Boolean = false,
    isLoadingMoreStudents: Boolean = false,
    onLoadMoreStudents: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val isVerifiedAdmin = UserRole.fromRaw(account.role) == UserRole.ADMIN && isAdminAllowlisted
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = GkcNavy,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White
                ),
                title = {
                    Column {
                        Text(
                            "GKC Admin Panel",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            appSettings.instituteName.ifBlank { CoachingCatalog.INSTITUTE_NAME },
                            style = MaterialTheme.typography.labelSmall,
                            color = GkcGold
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("admin_panel_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        if (!isVerifiedAdmin) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateCard(
                    title = "Admin Access Restricted",
                    subtitle = "Only verified Administrator Google accounts listed in the backend allowlist can open the Admin Panel."
                )
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(adminTabs.indices.toList()) { idx ->
                        val tab = adminTabs[idx]
                        FilterChip(
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx },
                            leadingIcon = {
                                Icon(tab.icon, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(tab.label, maxLines = 1) },
                            modifier = Modifier.testTag(tab.testTag)
                        )
                    }
                }
            }

            when (selectedTab) {
                0 -> AdminOverviewTab(
                    students = students,
                    teachers = teachers,
                    whitelist = whitelist,
                    materials = materials,
                    homeworkList = homeworkList,
                    assignments = assignments,
                    announcements = announcements,
                    activityLogs = activityLogs,
                    onJumpToTab = { selectedTab = it }
                )
                1 -> AdminTeachersTab(
                    whitelist = whitelist,
                    teachers = teachers,
                    users = users,
                    materials = materials,
                    homeworkList = homeworkList,
                    assignments = assignments,
                    adminSettings = adminSettings,
                    onSaveWhitelistSlot = onSaveWhitelistSlot,
                    onSetTeacherAccessActive = onSetTeacherAccessActive,
                    onRevokeTeacherAccess = onRevokeTeacherAccess,
                    onSaveAdminAllowlist = onSaveAdminAllowlist
                )
                2 -> AdminStudentsTab(
                    students = students,
                    homeworkSubmissions = homeworkSubmissions,
                    assignmentSubmissions = assignmentSubmissions,
                    results = results,
                    hasMoreStudents = hasMoreStudents,
                    isLoadingMoreStudents = isLoadingMoreStudents,
                    onLoadMoreStudents = onLoadMoreStudents,
                    onSetStudentActive = onSetStudentActive,
                    onAdminUpdateStudent = onAdminUpdateStudent
                )
                3 -> AdminMaterialsTab(
                    materials = materials,
                    onEditMaterial = onEditMaterial,
                    onSetMaterialPublished = onSetMaterialPublished,
                    onDeleteMaterial = onDeleteMaterial
                )
                4 -> AdminAcademicsTab(
                    homeworkList = homeworkList,
                    homeworkSubmissions = homeworkSubmissions,
                    assignments = assignments,
                    assignmentSubmissions = assignmentSubmissions,
                    examinations = examinations,
                    results = results,
                    onSetHomeworkPublished = onSetHomeworkPublished,
                    onDeleteHomework = onDeleteHomework,
                    onSetAssignmentPublished = onSetAssignmentPublished,
                    onDeleteAssignment = onDeleteAssignment,
                    onSetExamStatus = onSetExamStatus,
                    onDeleteExam = onDeleteExam
                )
                5 -> AdminNoticesTab(
                    announcements = announcements,
                    onOpenCreateNotice = onOpenCreateNotice,
                    onUpdateNotice = onUpdateNotice,
                    onToggleNoticePublished = onToggleNoticePublished,
                    onDeleteNotice = onDeleteNotice
                )
                6 -> AdminSettingsTab(
                    appSettings = appSettings,
                    aiConfig = aiConfig,
                    allAiUsage = allAiUsage,
                    onSaveSettings = onSaveSettings,
                    onSaveAiConfig = onSaveAiConfig
                )
                7 -> AdminReportsTab(
                    students = students,
                    teachers = teachers,
                    whitelist = whitelist,
                    materials = materials,
                    homeworkList = homeworkList,
                    homeworkSubmissions = homeworkSubmissions,
                    assignments = assignments,
                    assignmentSubmissions = assignmentSubmissions,
                    announcements = announcements,
                    notificationHistory = notificationHistory,
                    activityLogs = activityLogs
                )
            }
        }
    }
}

@Composable
private fun AdminOverviewTab(
    students: List<StudentProfile>,
    teachers: List<TeacherProfile>,
    whitelist: List<TeacherWhitelist>,
    materials: List<StudyMaterial>,
    homeworkList: List<Homework>,
    assignments: List<Assignment>,
    announcements: List<Announcement>,
    activityLogs: List<AdminActivityLog>,
    onJumpToTab: (Int) -> Unit
) {
    val activeTeachers = teachers.count { it.active }
        .coerceAtLeast(whitelist.count { it.active && it.status == "ACTIVE" && it.claimedByUid.isNotBlank() })
    val publishedNotices = announcements.count { it.published }
    val recentStudents = remember(students) { students.sortedByDescending { it.createdAt?.seconds ?: 0L }.take(5) }
    val recentUploads = remember(materials) { materials.sortedByDescending { it.createdAt?.seconds ?: 0L }.take(5) }
    val recentNotices = remember(announcements) { announcements.sortedByDescending { it.createdAt?.seconds ?: 0L }.take(4) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("Live Coaching Overview", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            Text(
                "All metrics stream live from Cloud Firestore.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    AdminStatCard("Students", students.size.toString(), "${students.count { it.active }} active", Modifier.weight(1f)) { onJumpToTab(2) }
                    AdminStatCard("Active Teachers", "$activeTeachers / 5", "${whitelist.size} slot(s) saved", Modifier.weight(1f)) { onJumpToTab(1) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    AdminStatCard("Study Materials", materials.size.toString(), "${materials.count { it.published }} published", Modifier.weight(1f)) { onJumpToTab(3) }
                    AdminStatCard("HW & Assignments", (homeworkList.size + assignments.size).toString(), "${homeworkList.size} HW • ${assignments.size} Asg", Modifier.weight(1f)) { onJumpToTab(4) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    AdminStatCard("Published Notices", publishedNotices.toString(), "${announcements.size} total notices", Modifier.weight(1f)) { onJumpToTab(5) }
                    AdminStatCard("Admin Audit Logs", activityLogs.size.toString(), "Immutable trail", Modifier.weight(1f)) { onJumpToTab(7) }
                }
            }
        }
        item {
            AdminSectionCard("Recent Student Registrations") {
                if (recentStudents.isEmpty()) {
                    Text("No registered students yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    recentStudents.forEach { st ->
                        Text(
                            "• ${st.fullName} — ${st.className} (${st.board}) • ${formatAdminDateShort(st.createdAt?.seconds)}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
        item {
            AdminSectionCard("Recent Uploads") {
                if (recentUploads.isEmpty()) {
                    Text("No study materials uploaded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    recentUploads.forEach { m ->
                        Text(
                            "• ${m.title} (${m.materialType} • ${m.className}) by ${m.teacherName}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
        item {
            AdminSectionCard("Recent Announcements") {
                if (recentNotices.isEmpty()) {
                    Text("No notices posted yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    recentNotices.forEach { n ->
                        Text(
                            "• ${n.title} (${n.targetClass}/${n.targetBoard}) — ${if (n.published) "Published" else "Draft"}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
        item {
            AdminSectionCard("Recent Teacher / Admin Activity") {
                if (activityLogs.isEmpty()) {
                    Text("No admin audit events recorded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    activityLogs.take(5).forEach { log ->
                        Text(
                            "• [${log.actionType}] ${log.summary}",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun AdminStatCard(
    label: String,
    value: String,
    caption: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    Card(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Spacer(Modifier.height(4.dp))
            Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = GkcNavy)
            Text(caption, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1)
        }
    }
}

@Composable
internal fun AdminSectionCard(
    title: String,
    content: @Composable () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = GkcNavy)
            content()
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AdminTeachersTab(
    whitelist: List<TeacherWhitelist>,
    teachers: List<TeacherProfile>,
    users: List<UserAccount>,
    materials: List<StudyMaterial>,
    homeworkList: List<Homework>,
    assignments: List<Assignment>,
    adminSettings: AdminSettings,
    onSaveWhitelistSlot: (String, String, String, String, String, String, String, String, String, Boolean, List<String>) -> Unit,
    onSetTeacherAccessActive: (String, String?, Boolean) -> Unit,
    onRevokeTeacherAccess: (String, String?) -> Unit,
    onSaveAdminAllowlist: (List<String>, List<String>) -> Unit
) {
    var slotId by remember { mutableStateOf("slot_1") }
    val currentSlot = whitelist.firstOrNull { it.slotId == slotId }
    var teacherEmail by remember(slotId, currentSlot) { mutableStateOf(currentSlot?.teacherEmail.orEmpty()) }
    var teacherUid by remember(slotId, currentSlot) { mutableStateOf(currentSlot?.teacherUid.orEmpty()) }
    var teacherPhone by remember(slotId, currentSlot) { mutableStateOf(currentSlot?.teacherPhone.orEmpty()) }
    var teacherName by remember(slotId, currentSlot) { mutableStateOf(currentSlot?.fullName.orEmpty()) }
    var teacherSubj by remember(slotId, currentSlot) { mutableStateOf(currentSlot?.subject.orEmpty()) }
    var teacherQual by remember(slotId, currentSlot) { mutableStateOf(currentSlot?.qualification.orEmpty()) }
    var teacherDesig by remember(slotId, currentSlot) { mutableStateOf(currentSlot?.designation.orEmpty()) }
    var slotStatus by remember(slotId, currentSlot) { mutableStateOf(currentSlot?.status ?: "RESERVED_NOT_CONFIGURED") }
    var selectedPerms by remember(slotId, currentSlot) {
        mutableStateOf(
            currentSlot?.permissions?.toSet()
                ?: CoachingCatalog.teacherPermissions.map { it.first }.toSet()
        )
    }

    var adminEmailsText by remember(adminSettings) {
        mutableStateOf(adminSettings.adminEmails.ifEmpty { listOf(CoachingCatalog.ADMIN_EMAIL) }.joinToString(", "))
    }
    var adminUidsText by remember(adminSettings) { mutableStateOf(adminSettings.adminUids.joinToString(", ")) }
    var pendingRevokeSlot by remember { mutableStateOf<TeacherWhitelist?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = GkcGoldContainer.copy(alpha = 0.65f)),
                border = BorderStroke(1.dp, GkcGold),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                    Icon(Icons.Filled.Shield, contentDescription = null, tint = GkcNavy)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Maximum 5 authorized teacher slots enforced by Firestore Security Rules. Authorization requires verified Google Email or UID — phone numbers alone never grant access.",
                        style = MaterialTheme.typography.bodySmall,
                        color = GkcNavy
                    )
                }
            }
        }
        item {
            AdminSectionCard("Configure Slot (Max 5)") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CoachingCatalog.teacherSlots) { s ->
                        FilterChip(
                            selected = slotId == s,
                            onClick = { slotId = s },
                            label = { Text(s.replace("_", " ").uppercase()) },
                            modifier = Modifier.testTag("admin_slot_$s")
                        )
                    }
                }
                if (users.isNotEmpty()) {
                    Text("Quick-fill from signed-in Google accounts:", style = MaterialTheme.typography.labelSmall)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(users.take(10), key = { "u_${it.userId}" }) { u ->
                            FilterChip(
                                selected = teacherEmail.equals(u.email, ignoreCase = true) && u.email.isNotBlank(),
                                onClick = {
                                    if (u.email.isNotBlank()) teacherEmail = u.email
                                    if (u.userId.isNotBlank()) teacherUid = u.userId
                                    if (teacherName.isBlank()) teacherName = u.fullName
                                },
                                label = { Text(u.fullName.ifBlank { u.email.take(16) }) }
                            )
                        }
                    }
                }
                OutlinedTextField(value = teacherName, onValueChange = { teacherName = it }, label = { Text("Teacher / Slot Name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = teacherEmail, onValueChange = { teacherEmail = it }, label = { Text("Verified Google Email") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = teacherUid, onValueChange = { teacherUid = it }, label = { Text("Google UID (optional if email set)") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(
                    value = teacherPhone, onValueChange = { teacherPhone = it },
                    label = { Text("Display Phone (reference only)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(value = teacherSubj, onValueChange = { teacherSubj = it }, label = { Text("Subject") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = teacherQual, onValueChange = { teacherQual = it }, label = { Text("Qualification") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = teacherDesig, onValueChange = { teacherDesig = it }, label = { Text("Designation") }, modifier = Modifier.fillMaxWidth())
                Text("Slot Status", style = MaterialTheme.typography.labelSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf("ACTIVE" to "Active", "PENDING_CONFIRMATION" to "Pending / Inactive", "RESERVED_NOT_CONFIGURED" to "Reserved")) { (code, lbl) ->
                        FilterChip(selected = slotStatus == code, onClick = { slotStatus = code }, label = { Text(lbl) })
                    }
                }
                Text("Assigned Teaching Permissions", style = MaterialTheme.typography.labelSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    CoachingCatalog.teacherPermissions.forEach { (code, label) ->
                        val checked = selectedPerms.contains(code)
                        FilterChip(
                            selected = checked,
                            onClick = {
                                selectedPerms = if (checked) selectedPerms - code else selectedPerms + code
                            },
                            label = { Text(label) }
                        )
                    }
                }
                Button(
                    onClick = {
                        onSaveWhitelistSlot(
                            slotId, teacherEmail, teacherUid, teacherPhone, teacherName,
                            teacherSubj, teacherQual, teacherDesig, slotStatus,
                            slotStatus == "ACTIVE", selectedPerms.toList()
                        )
                    },
                    enabled = teacherName.trim().length >= 2 &&
                        (slotStatus != "ACTIVE" || teacherEmail.contains("@") || teacherUid.trim().length >= 6),
                    modifier = Modifier.fillMaxWidth().testTag("admin_save_slot_btn")
                ) { Text("Save $slotId") }
            }
        }
        item {
            Text("Authorized Teacher Slots (${whitelist.size} / 5)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
        }
        items(whitelist, key = { it.slotId }) { slot ->
            val matchedTeacher = teachers.firstOrNull { it.slotId == slot.slotId || (slot.claimedByUid.isNotBlank() && it.userId == slot.claimedByUid) }
            val uid = matchedTeacher?.userId ?: slot.claimedByUid.ifBlank { slot.teacherUid }
            val uploadCount = materials.count { it.teacherId == uid && uid.isNotBlank() }
            val hwCount = homeworkList.count { it.teacherId == uid && uid.isNotBlank() }
            val asgCount = assignments.count { it.teacherId == uid && uid.isNotBlank() }
            Card(
                border = BorderStroke(1.dp, if (slot.active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${slot.slotId.uppercase()} • ${slot.fullName}", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                listOf(slot.teacherEmail, slot.subject, slot.teacherPhone).filter { it.isNotBlank() }.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                "Activity: $uploadCount material(s) • $hwCount HW • $asgCount assignment(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = GkcTealSuccess
                            )
                            Text(
                                "Status: ${slot.status}" + if (slot.permissions.isNotEmpty()) " • Perms: ${slot.permissions.size}" else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (slot.active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                            )
                        }
                        IconButton(
                            onClick = { onSetTeacherAccessActive(slot.slotId, uid.ifBlank { null }, !slot.active) },
                            modifier = Modifier.testTag("admin_toggle_teacher_${slot.slotId}")
                        ) {
                            Icon(
                                if (slot.active) Icons.Filled.Block else Icons.Filled.CheckCircle,
                                contentDescription = if (slot.active) "Deactivate teacher" else "Activate teacher",
                                tint = if (slot.active) MaterialTheme.colorScheme.error else GkcTealSuccess
                            )
                        }
                        IconButton(
                            onClick = { pendingRevokeSlot = slot },
                            modifier = Modifier.testTag("admin_revoke_teacher_${slot.slotId}")
                        ) {
                            Icon(Icons.Filled.Delete, contentDescription = "Revoke teacher access", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
        item {
            AdminSectionCard("Verified Administrator Allowlist") {
                OutlinedTextField(
                    value = adminEmailsText, onValueChange = { adminEmailsText = it },
                    label = { Text("Approved Admin Google Emails (comma-separated)") },
                    minLines = 2, modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = adminUidsText, onValueChange = { adminUidsText = it },
                    label = { Text("Approved Admin Google UIDs (comma-separated)") },
                    minLines = 2, modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        val emails = adminEmailsText.split(",", "\n").map { it.trim().lowercase() }.filter { it.contains("@") }.distinct()
                        val uids = adminUidsText.split(",", "\n").map { it.trim() }.filter { it.isNotBlank() }.distinct()
                        onSaveAdminAllowlist(emails, uids)
                    },
                    modifier = Modifier.fillMaxWidth().testTag("admin_save_allowlist_btn")
                ) { Text("Save Admin Allowlist") }
            }
        }
    }

    pendingRevokeSlot?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingRevokeSlot = null },
            title = { Text("Revoke Teacher Access?") },
            text = { Text("Remove ${target.fullName} (${target.slotId}) from the authorized whitelist and deactivate their faculty profile?") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onRevokeTeacherAccess(target.slotId, target.claimedByUid.ifBlank { target.teacherUid }.ifBlank { null })
                        pendingRevokeSlot = null
                    }
                ) { Text("Revoke") }
            },
            dismissButton = { TextButton(onClick = { pendingRevokeSlot = null }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun AdminStudentsTab(
    students: List<StudentProfile>,
    homeworkSubmissions: List<HomeworkSubmission>,
    assignmentSubmissions: List<Submission>,
    results: List<ExamResult>,
    hasMoreStudents: Boolean,
    isLoadingMoreStudents: Boolean,
    onLoadMoreStudents: () -> Unit,
    onSetStudentActive: (String, String, Boolean) -> Unit,
    onAdminUpdateStudent: (String, String, String, String, String, String, String, String) -> Unit
) {
    var search by remember { mutableStateOf("") }
    var classFilter by remember { mutableStateOf("All") }
    var boardFilter by remember { mutableStateOf("ALL") }
    var editingStudent by remember { mutableStateOf<StudentProfile?>(null) }
    var togglingStudent by remember { mutableStateOf<StudentProfile?>(null) }

    val filtered = remember(students, search, classFilter, boardFilter) {
        students.filter { st ->
            val qOk = search.isBlank() ||
                st.fullName.contains(search, ignoreCase = true) ||
                st.email.contains(search, ignoreCase = true)
            val cOk = classFilter == "All" || st.className.equals(classFilter, ignoreCase = true)
            val bOk = boardFilter == "ALL" || st.board.equals(boardFilter, ignoreCase = true)
            qOk && cOk && bOk
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = search, onValueChange = { search = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                label = { Text("Search students by name or email") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("admin_student_search")
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(selected = classFilter == "All", onClick = { classFilter = "All" }, label = { Text("All Classes") })
                }
                items(CoachingCatalog.classesList) { c ->
                    FilterChip(selected = classFilter == c, onClick = { classFilter = c }, label = { Text(c.removePrefix("Class ")) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 6.dp)) {
                listOf("ALL", "CBSE", "BSEB").forEach { b ->
                    FilterChip(selected = boardFilter == b, onClick = { boardFilter = b }, label = { Text(b) })
                }
            }
            Text(
                "Showing ${filtered.size} of ${students.size} loaded student(s)" +
                    if (hasMoreStudents) " • more pages available" else "",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (filtered.isEmpty()) {
            item { EmptyStateCard(title = "No matching students", subtitle = "Adjust your search or class/board filter.") }
        } else {
            items(filtered, key = { it.userId }) { st ->
                val hwSubs = homeworkSubmissions.count { it.studentId == st.userId }
                val asgSubs = assignmentSubmissions.count { it.studentId == st.userId }
                val examCount = results.count { it.studentId == st.userId }
                Card(
                    border = BorderStroke(1.dp, if (st.active) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.error),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(st.fullName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "${st.className} • ${st.board} • Sec ${st.section}" +
                                        (if (st.rollNumber.isNotBlank()) " • Roll ${st.rollNumber}" else ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    "${st.email.ifBlank { "No email" }} • Joined ${formatAdminDateShort(st.createdAt?.seconds)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    "Activity: $hwSubs HW • $asgSubs Asg • $examCount Test(s) • ${if (st.active) "Active" else "Deactivated"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (st.active) GkcTealSuccess else MaterialTheme.colorScheme.error
                                )
                            }
                            IconButton(onClick = { editingStudent = st }, modifier = Modifier.testTag("admin_edit_student_${st.userId}")) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit student profile")
                            }
                            IconButton(onClick = { togglingStudent = st }, modifier = Modifier.testTag("admin_toggle_student_${st.userId}")) {
                                Icon(
                                    if (st.active) Icons.Filled.Block else Icons.Filled.CheckCircle,
                                    contentDescription = if (st.active) "Deactivate student" else "Activate student",
                                    tint = if (st.active) MaterialTheme.colorScheme.error else GkcTealSuccess
                                )
                            }
                        }
                    }
                }
            }
            if (hasMoreStudents) {
                item {
                    OutlinedButton(
                        onClick = onLoadMoreStudents,
                        enabled = !isLoadingMoreStudents,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_load_more_students")
                    ) {
                        if (isLoadingMoreStudents) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Loading next page...")
                        } else {
                            Text("Load More Students")
                        }
                    }
                }
            }
        }
    }

    togglingStudent?.let { st ->
        AlertDialog(
            onDismissRequest = { togglingStudent = null },
            title = { Text(if (st.active) "Deactivate Student?" else "Activate Student?") },
            text = { Text("${if (st.active) "Deactivate" else "Reactivate"} access for ${st.fullName} (${st.className}, ${st.board})?") },
            confirmButton = {
                Button(onClick = {
                    onSetStudentActive(st.userId, st.fullName, !st.active)
                    togglingStudent = null
                }) { Text(if (st.active) "Deactivate" else "Activate") }
            },
            dismissButton = { TextButton(onClick = { togglingStudent = null }) { Text("Cancel") } }
        )
    }

    editingStudent?.let { st ->
        var name by remember { mutableStateOf(st.fullName) }
        var cls by remember { mutableStateOf(st.className) }
        var board by remember { mutableStateOf(st.board) }
        var section by remember { mutableStateOf(st.section) }
        var roll by remember { mutableStateOf(st.rollNumber) }
        var phone by remember { mutableStateOf(st.mobileNumber) }
        var parentPhone by remember { mutableStateOf(st.parentContact) }
        AlertDialog(
            onDismissRequest = { editingStudent = null },
            title = { Text("Edit Student Profile") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") })
                    OutlinedTextField(value = cls, onValueChange = { cls = it }, label = { Text("Class (e.g. Class 10)") })
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("CBSE", "BSEB").forEach { b ->
                            FilterChip(selected = board == b, onClick = { board = b }, label = { Text(b) })
                        }
                    }
                    OutlinedTextField(value = section, onValueChange = { section = it }, label = { Text("Section") })
                    OutlinedTextField(value = roll, onValueChange = { roll = it }, label = { Text("Roll Number") })
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Mobile Number") })
                    OutlinedTextField(value = parentPhone, onValueChange = { parentPhone = it }, label = { Text("Parent Contact") })
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAdminUpdateStudent(st.userId, name, cls, board, section, roll, phone, parentPhone)
                        editingStudent = null
                    },
                    enabled = name.trim().isNotEmpty()
                ) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { editingStudent = null }) { Text("Cancel") } }
        )
    }
}
