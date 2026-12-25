package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Class
import androidx.compose.material.icons.filled.ContactPhone
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.Announcement
import com.example.data.Assignment
import com.example.data.CoachingClass
import com.example.data.ExamResult
import com.example.data.Examination
import com.example.data.Homework
import com.example.data.HomeworkSubmission
import com.example.data.NotificationItem
import com.example.data.StudentProfile
import com.example.data.StudyMaterial
import com.example.data.Submission
import com.example.data.UserAccount
import com.example.data.UserRole
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.GkcGold
import com.example.ui.theme.GkcGoldContainer
import com.example.ui.theme.GkcNavy
import com.example.ui.theme.GkcRoyalBlue
import com.example.ui.theme.GkcTealSuccess
import com.example.viewmodel.UiState

private data class ActivityFeedItem(
    val id: String,
    val title: String,
    val subtitle: String,
    val tag: String,
    val timestampSeconds: Long
)

@Composable
fun HomeScreen(
    strings: AppStrings,
    account: UserAccount,
    studentProfile: StudentProfile?,
    allStudents: List<StudentProfile>,
    classesList: List<CoachingClass>,
    materialsList: List<StudyMaterial>,
    homeworkState: UiState<List<Homework>>,
    homeworkSubmissionsState: UiState<List<HomeworkSubmission>>,
    assignmentsState: UiState<List<Assignment>>,
    submissionsState: UiState<List<Submission>>,
    examsState: UiState<List<Examination>>,
    resultsState: UiState<List<ExamResult>>,
    announcementsState: UiState<List<Announcement>>,
    notifications: List<NotificationItem>,
    isOnline: Boolean,
    onOpenAiAssistant: () -> Unit,
    onOpenTeachersDirectory: () -> Unit,
    onOpenStudyOrUploadTab: () -> Unit,
    onOpenHomeworkTab: () -> Unit,
    onOpenResultsOrStudentsTab: () -> Unit,
    onOpenUploadMaterial: () -> Unit,
    onOpenCreateHomework: () -> Unit,
    onOpenCreateAssignment: () -> Unit,
    onOpenCreateExam: () -> Unit,
    onOpenCreateAnnouncement: () -> Unit,
    onOpenClassesSubjects: () -> Unit,
    onOpenAdminConsole: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenNoticeBoard: () -> Unit = {},
    onOpenContactUs: () -> Unit = {},
    onOpenCoachingFeatures: () -> Unit,
    onOpenCoachingLocation: () -> Unit,
    onOpenTeacherAiControls: () -> Unit = {},
    onTakeExam: (Examination) -> Unit,
    onDeleteAnnouncement: (String) -> Unit
) {
    val role = UserRole.fromRaw(account.role)
    val isTeacherOrAdmin = role == UserRole.TEACHER || role == UserRole.ADMIN
    val unreadCount = notifications.count { !it.read }

    val homeworkList = (homeworkState as? UiState.Success)?.data.orEmpty()
    val hwSubs = (homeworkSubmissionsState as? UiState.Success)?.data.orEmpty()
    val assignments = (assignmentsState as? UiState.Success)?.data.orEmpty()
    val assignmentSubs = (submissionsState as? UiState.Success)?.data.orEmpty()
    val exams = (examsState as? UiState.Success)?.data.orEmpty()
    val results = (resultsState as? UiState.Success)?.data.orEmpty()
    val announcements = (announcementsState as? UiState.Success)?.data.orEmpty()

    val recentActivities = remember(hwSubs, assignmentSubs, results, materialsList, announcements) {
        buildList {
            hwSubs.take(4).forEach {
                add(
                    ActivityFeedItem(
                        id = "hws_${it.id}",
                        title = "Homework: ${it.homeworkTitle}",
                        subtitle = "${it.studentName} (${it.className}) • ${it.status}",
                        tag = "Homework",
                        timestampSeconds = it.createdAt?.seconds ?: 0L
                    )
                )
            }
            assignmentSubs.take(4).forEach {
                add(
                    ActivityFeedItem(
                        id = "asgs_${it.id}",
                        title = "Assignment: ${it.assignmentTitle}",
                        subtitle = "${it.studentName} • ${it.status}",
                        tag = "Assignment",
                        timestampSeconds = it.createdAt?.seconds ?: 0L
                    )
                )
            }
            results.take(4).forEach {
                add(
                    ActivityFeedItem(
                        id = "res_${it.id}",
                        title = "Test: ${it.examTitle}",
                        subtitle = "${it.studentName} scored ${it.score}/${it.totalMarks} (${it.percentage}%)",
                        tag = "Exam",
                        timestampSeconds = it.createdAt?.seconds ?: 0L
                    )
                )
            }
            materialsList.take(3).forEach {
                add(
                    ActivityFeedItem(
                        id = "mat_${it.id}",
                        title = "Material: ${it.title}",
                        subtitle = "${it.subject} • ${it.className} (${it.board})",
                        tag = it.materialType,
                        timestampSeconds = it.createdAt?.seconds ?: 0L
                    )
                )
            }
        }.sortedByDescending { it.timestampSeconds }.take(6)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Hero Header Banner
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = GkcNavy),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.gkc_hero_banner_1797243401933),
                        contentDescription = strings.instituteName,
                        contentScale = ContentScale.Crop,
                        alpha = 0.25f,
                        modifier = Modifier.matchParentSize()
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        GkcNavy.copy(alpha = 0.92f),
                                        GkcRoyalBlue.copy(alpha = 0.78f)
                                    )
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = CircleShape,
                                    border = BorderStroke(1.5.dp, GkcGold),
                                    modifier = Modifier.size(46.dp)
                                ) {
                                    if (account.photoUrl.isNotBlank()) {
                                        AsyncImage(
                                            model = account.photoUrl,
                                            contentDescription = account.fullName.ifBlank { strings.appBrand },
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Surface(color = Color.White, modifier = Modifier.fillMaxSize()) {
                                            Image(
                                                painter = painterResource(id = R.drawable.gkc_logo),
                                                contentDescription = strings.appBrand,
                                                contentScale = ContentScale.Fit,
                                                modifier = Modifier.padding(2.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = strings.appBrand,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White
                                    )
                                    Text(
                                        text = strings.instituteName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GkcGold
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isOnline) GkcTealSuccess.copy(alpha = 0.25f) else Color.Red.copy(alpha = 0.3f)
                                ) {
                                    Text(
                                        text = if (isOnline) strings.onlineLabel else "Offline",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onOpenNotifications,
                                    modifier = Modifier.testTag("home_notifications_button")
                                ) {
                                    BadgedBox(
                                        badge = {
                                            if (unreadCount > 0) {
                                                Badge { Text(unreadCount.toString()) }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Notifications,
                                            contentDescription = strings.notifications,
                                            tint = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Namaste, ${account.fullName.ifBlank { "Learner" }}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = Color.White
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = GkcGold
                            ) {
                                Text(
                                    text = when (role) {
                                        UserRole.ADMIN -> "ADMIN"
                                        UserRole.TEACHER -> "TEACHER"
                                        UserRole.STUDENT -> "${account.className} • ${account.board}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GkcNavy,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Text(
                                text = strings.tagline,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }
        }

        // 2. Admin Console Banner (Admin Role Only)
        if (role == UserRole.ADMIN) {
            item {
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = GkcGoldContainer),
                    border = BorderStroke(1.dp, GkcGold),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenAdminConsole() }
                        .testTag("admin_console_card")
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.AdminPanelSettings,
                            contentDescription = strings.adminConsole,
                            tint = GkcNavy,
                            modifier = Modifier.size(34.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.adminConsole,
                                style = MaterialTheme.typography.titleMedium,
                                color = GkcNavy
                            )
                            Text(
                                text = "Authorize 5 teacher slots, manage admins & institute settings",
                                style = MaterialTheme.typography.bodySmall,
                                color = GkcNavy.copy(alpha = 0.8f)
                            )
                        }
                        FilledTonalButton(onClick = onOpenAdminConsole) {
                            Text("Open")
                        }
                    }
                }
            }
        }

        // 3. Role-specific Dashboards
        if (isTeacherOrAdmin) {
            // Teacher Overview 4 Cards (2x2 grid)
            item {
                Text(
                    text = strings.teacherDashboard,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OverviewStatCard(
                            label = "Total Students",
                            value = "${allStudents.size}",
                            icon = Icons.Filled.People,
                            onClick = onOpenResultsOrStudentsTab,
                            modifier = Modifier.weight(1f)
                        )
                        OverviewStatCard(
                            label = "Study Materials",
                            value = "${materialsList.size}",
                            icon = Icons.Filled.MenuBook,
                            onClick = onOpenStudyOrUploadTab,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OverviewStatCard(
                            label = "Total Assignments",
                            value = "${homeworkList.size + assignments.size}",
                            icon = Icons.AutoMirrored.Filled.Assignment,
                            onClick = onOpenHomeworkTab,
                            modifier = Modifier.weight(1f)
                        )
                        OverviewStatCard(
                            label = "Total Classes",
                            value = "${classesList.size}",
                            icon = Icons.Filled.Class,
                            onClick = onOpenClassesSubjects,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Teacher Quick Actions
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        ActionShortcutCard(
                            title = "Upload Notes",
                            subtitle = "PDF / Doc / Video",
                            icon = Icons.Filled.UploadFile,
                            testTag = "teacher_upload_shortcut",
                            onClick = onOpenUploadMaterial
                        )
                    }
                    item {
                        ActionShortcutCard(
                            title = "Add Homework",
                            subtitle = "Daily classwork",
                            icon = Icons.AutoMirrored.Filled.Assignment,
                            testTag = "teacher_homework_shortcut",
                            onClick = onOpenCreateHomework
                        )
                    }
                    item {
                        ActionShortcutCard(
                            title = "Assignment",
                            subtitle = "Graded task",
                            icon = Icons.Filled.Add,
                            testTag = "teacher_assignment_shortcut",
                            onClick = onOpenCreateAssignment
                        )
                    }
                    item {
                        ActionShortcutCard(
                            title = "Create Test",
                            subtitle = "Online MCQ",
                            icon = Icons.Filled.Quiz,
                            testTag = "teacher_exam_shortcut",
                            onClick = onOpenCreateExam
                        )
                    }
                    item {
                        ActionShortcutCard(
                            title = "Post Notice",
                            subtitle = "Announcement",
                            icon = Icons.Filled.Campaign,
                            testTag = "teacher_notice_shortcut",
                            onClick = onOpenCreateAnnouncement
                        )
                    }
                    item {
                        ActionShortcutCard(
                            title = "GKC AI",
                            subtitle = "AI Teacher",
                            icon = Icons.Filled.AutoAwesome,
                            testTag = "teacher_ai_shortcut",
                            onClick = onOpenAiAssistant
                        )
                    }
                    item {
                        ActionShortcutCard(
                            title = "AI Rules",
                            subtitle = "Class & stats",
                            icon = Icons.Filled.AdminPanelSettings,
                            testTag = "teacher_ai_controls_shortcut",
                            onClick = onOpenTeacherAiControls
                        )
                    }
                    item {
                        ActionShortcutCard(
                            title = "Faculty",
                            subtitle = "Teachers list",
                            icon = Icons.Filled.Groups,
                            testTag = "teacher_directory_shortcut",
                            onClick = onOpenTeachersDirectory
                        )
                    }
                }
            }

            // Recent Activities
            item {
                SectionHeaderRow(title = strings.recentActivities)
            }
            if (recentActivities.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No recent activities yet",
                        subtitle = "Student submissions, exam scores, and newly uploaded notes appear here."
                    )
                }
            } else {
                items(recentActivities, key = { it.id }) { act ->
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(act.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    act.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = act.tag,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // Student Stats & AI CTA
            val pendingHwCount = homeworkList.count { hw -> hwSubs.none { it.homeworkId == hw.id } } +
                assignments.count { asg -> assignmentSubs.none { it.assignmentId == asg.id } }

            item {
                val attendance = studentProfile?.attendancePercent ?: 95L
                val avgScore = if (results.isNotEmpty()) {
                    results.map { it.percentage }.average().toInt()
                } else {
                    (studentProfile?.averageScore ?: 0L).toInt()
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatMiniCard(
                        label = "Attendance",
                        value = "$attendance%",
                        modifier = Modifier.weight(1f)
                    )
                    StatMiniCard(
                        label = "Avg Score",
                        value = "$avgScore%",
                        modifier = Modifier.weight(1f)
                    )
                    StatMiniCard(
                        label = "Pending",
                        value = "$pendingHwCount",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                ElevatedCard(
                    onClick = onOpenAiAssistant,
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_ai_cta")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.gkc_ai_emblem_1797243421805),
                            contentDescription = strings.aiAssistantTitle,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.aiAssistantTitle,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${strings.aiTagline} Ask via Text, Photo, PDF or Voice.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Recent Study Materials (Student)
            item {
                SectionHeaderRow(
                    title = "Recent Study Materials",
                    actionLabel = "View All",
                    onAction = onOpenStudyOrUploadTab
                )
            }
            if (materialsList.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No study materials published yet",
                        subtitle = "Notes and PDFs for ${account.className} (${account.board}) appear here."
                    )
                }
            } else {
                items(materialsList.take(3), key = { "hmat_${it.id}" }) { mat ->
                    Card(
                        onClick = onOpenStudyOrUploadTab,
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.MenuBook, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(mat.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    "${mat.subject} • ${mat.materialType}" + (mat.chapter.takeIf { it.isNotBlank() }?.let { " • $it" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            // Pending Homework (Student)
            item {
                SectionHeaderRow(
                    title = "Pending Homework",
                    actionLabel = "Open",
                    onAction = onOpenHomeworkTab
                )
            }
            val pendingHomeworks = homeworkList.filter { hw -> hwSubs.none { it.homeworkId == hw.id } }
            if (pendingHomeworks.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "All caught up!",
                        subtitle = "Open the Homework tab to check assignments and teacher feedback."
                    )
                }
            } else {
                items(pendingHomeworks.take(3), key = { "phw_${it.id}" }) { hw ->
                    Card(
                        onClick = onOpenHomeworkTab,
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(hw.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${hw.subject} • Due: ${hw.dueDateLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Text("Submit →", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }

            // Upcoming Online Tests (Student)
            val openExams = exams.filter { !it.closed }
            item {
                SectionHeaderRow(
                    title = "Upcoming Tests",
                    actionLabel = "Results",
                    onAction = onOpenResultsOrStudentsTab
                )
            }
            if (openExams.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No active tests right now",
                        subtitle = "Published weekly tests for ${account.className} (${account.board}) appear here."
                    )
                }
            } else {
                items(openExams.take(3), key = { "uexam_${it.id}" }) { exam ->
                    val attempted = results.firstOrNull { it.examId == exam.id }
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exam.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "${exam.subject} • ${exam.durationMinutes} min • ${exam.totalMarks} marks",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (attempted != null) {
                                    Text(
                                        "Last Score: ${attempted.score}/${attempted.totalMarks} (${attempted.percentage}%)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GkcTealSuccess
                                    )
                                }
                            }
                            Button(onClick = { onTakeExam(exam) }) {
                                Text(if (attempted == null) "Start" else "Attempt")
                            }
                        }
                    }
                }
            }
        }

        // Announcements (Both Teacher & Student)
        item {
            SectionHeaderRow(
                title = strings.announcements,
                actionLabel = if (isTeacherOrAdmin) "+ Notice" else "View All",
                onAction = if (isTeacherOrAdmin) onOpenCreateAnnouncement else onOpenNoticeBoard
            )
        }
        if (announcements.isEmpty()) {
            item {
                EmptyStateCard(
                    title = "No announcements yet",
                    subtitle = "Class notices, holidays, and exam updates appear here."
                )
            }
        } else {
            items(announcements.take(4), key = { "ann_${it.id}" }) { notice ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(
                        containerColor = if (notice.priority == "URGENT") GkcGoldContainer else MaterialTheme.colorScheme.surface
                    ),
                    border = BorderStroke(
                        1.dp,
                        if (notice.priority == "URGENT") GkcGold else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Filled.Campaign,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = notice.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (isTeacherOrAdmin && (notice.authorId == account.userId || role == UserRole.ADMIN)) {
                                IconButton(
                                    onClick = { onDeleteAnnouncement(notice.id) },
                                    modifier = Modifier.testTag("home_delete_notice_${notice.id}")
                                ) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = "Delete notice",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = notice.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${notice.category.replace("_", " ")} • ${notice.targetClass} (${notice.targetBoard}) • By ${notice.authorName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Coaching Features, Notice Board, Contact & Location Quick Links
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenNoticeBoard,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("open_notices_button")
                    ) {
                        Icon(Icons.Filled.Campaign, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Notices", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onOpenContactUs,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("open_contact_button")
                    ) {
                        Icon(Icons.Filled.ContactPhone, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Contact", maxLines = 1)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onOpenCoachingFeatures,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("open_features_button")
                    ) {
                        Icon(Icons.Filled.Star, contentDescription = null, tint = GkcGold)
                        Spacer(Modifier.width(6.dp))
                        Text("About Us", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onOpenCoachingLocation,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("open_location_button")
                    ) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Location", maxLines = 1)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun OverviewStatCard(
    label: String,
    value: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    ElevatedCard(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = label, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                }
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(value, style = MaterialTheme.typography.headlineSmall, color = MaterialTheme.colorScheme.primary)
                Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

@Composable
private fun ActionShortcutCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    ElevatedCard(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        modifier = Modifier
            .width(142.dp)
            .testTag(testTag)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, maxLines = 1)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun StatMiniCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SectionHeaderRow(
    title: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (actionLabel != null && onAction != null) {
            FilledTonalButton(onClick = onAction, modifier = Modifier.height(36.dp)) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text(actionLabel, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
fun EmptyStateCard(title: String, subtitle: String) {
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Filled.School,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.width(12.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
