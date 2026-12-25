package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.Assignment
import com.example.data.CoachingCatalog
import com.example.data.ExamResult
import com.example.data.ExamSubmission
import com.example.data.Examination
import com.example.data.Homework
import com.example.data.HomeworkSubmission
import com.example.data.StudentProfile
import com.example.data.Submission
import com.example.data.UserAccount
import com.example.ui.theme.GkcGold
import com.example.ui.theme.GkcNavy
import com.example.ui.theme.GkcTealSuccess
import com.example.viewmodel.UiState

@Composable
fun TeacherAcademicHubScreen(
    account: UserAccount,
    homeworkState: UiState<List<Homework>>,
    homeworkSubmissionsState: UiState<List<HomeworkSubmission>>,
    assignmentsState: UiState<List<Assignment>>,
    submissionsState: UiState<List<Submission>>,
    examsState: UiState<List<Examination>>,
    examSubmissionsState: UiState<List<ExamSubmission>>,
    resultsState: UiState<List<ExamResult>>,
    onOpenCreateHomework: () -> Unit,
    onDeleteHomework: (String) -> Unit,
    onReviewHomework: (HomeworkSubmission) -> Unit,
    onOpenCreateAssignment: () -> Unit,
    onDeleteAssignment: (String) -> Unit,
    onGradeSubmission: (Submission) -> Unit,
    onOpenCreateExam: () -> Unit,
    onToggleExamStatus: (examId: String, published: Boolean, closed: Boolean, resultsPublished: Boolean) -> Unit,
    onDeleteExam: (String) -> Unit
) {
    val context = LocalContext.current
    var selectedSection by remember { mutableIntStateOf(0) }
    val homeworkList = (homeworkState as? UiState.Success)?.data.orEmpty()
    val hwSubs = (homeworkSubmissionsState as? UiState.Success)?.data.orEmpty()
    val assignments = (assignmentsState as? UiState.Success)?.data.orEmpty()
    val assignmentSubs = (submissionsState as? UiState.Success)?.data.orEmpty()
    val exams = (examsState as? UiState.Success)?.data.orEmpty()
    val examSubs = (examSubmissionsState as? UiState.Success)?.data.orEmpty()
    val results = (resultsState as? UiState.Success)?.data.orEmpty()

    var selectedExamForScores by remember { mutableStateOf<Examination?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Teaching Hub", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Homework, Graded Assignments & Online Tests",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = {
                            when (selectedSection) {
                                0 -> onOpenCreateHomework()
                                1 -> onOpenCreateAssignment()
                                else -> onOpenCreateExam()
                            }
                        },
                        modifier = Modifier.testTag("teacher_hub_create_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(
                            when (selectedSection) {
                                0 -> "Homework"
                                1 -> "Assignment"
                                else -> "Test"
                            }
                        )
                    }
                }
                TabRow(selectedTabIndex = selectedSection) {
                    Tab(
                        selected = selectedSection == 0,
                        onClick = { selectedSection = 0 },
                        text = { Text("Homework (${homeworkList.size})", maxLines = 1) }
                    )
                    Tab(
                        selected = selectedSection == 1,
                        onClick = { selectedSection = 1 },
                        text = { Text("Assign (${assignments.size})", maxLines = 1) }
                    )
                    Tab(
                        selected = selectedSection == 2,
                        onClick = { selectedSection = 2 },
                        text = { Text("Tests (${exams.size})", maxLines = 1) }
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (selectedSection) {
                0 -> {
                    item {
                        SectionHeaderRow(
                            title = "Daily Homework (${homeworkList.size})",
                            actionLabel = "+ Create",
                            onAction = onOpenCreateHomework
                        )
                    }
                    if (homeworkList.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No homework created yet",
                                subtitle = "Create class homework with instructions, due date, and optional PDF/image attachment."
                            )
                        }
                    } else {
                        items(homeworkList, key = { "thw_${it.id}" }) { hw ->
                            val subCount = hwSubs.count { it.homeworkId == hw.id }
                            val reviewedCount = hwSubs.count { it.homeworkId == hw.id && it.status == "REVIEWED" }
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(hw.title, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "${hw.subject} • ${hw.className} (${hw.board}) • Due: ${hw.dueDateLabel}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(onClick = { onDeleteHomework(hw.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete homework", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(hw.description, style = MaterialTheme.typography.bodyMedium)
                                    if (hw.attachmentUrl.isNotBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        OutlinedButton(
                                            onClick = {
                                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(hw.attachmentUrl))) }
                                            },
                                            modifier = Modifier.height(36.dp)
                                        ) {
                                            Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(hw.attachmentName.ifBlank { "View Attachment" }, maxLines = 1)
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        "Submissions: $subCount • Reviewed: $reviewedCount",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = GkcTealSuccess
                                    )
                                }
                            }
                        }
                    }

                    item {
                        Spacer(Modifier.height(6.dp))
                        SectionHeaderRow(title = "Homework Submissions (${hwSubs.size})")
                    }
                    if (hwSubs.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No homework submissions yet",
                                subtitle = "Student solutions and uploaded files will appear here for review."
                            )
                        }
                    } else {
                        items(hwSubs, key = { "hwsub_${it.id}" }) { sub ->
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(sub.homeworkTitle, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "${sub.studentName} • ${sub.className} (${sub.board})",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (sub.status == "REVIEWED") GkcTealSuccess.copy(alpha = 0.15f) else Color(0xFFE3F2FD)
                                        ) {
                                            Text(
                                                sub.status,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (sub.status == "REVIEWED") GkcTealSuccess else GkcNavy,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(sub.answerText, style = MaterialTheme.typography.bodySmall)
                                    if (sub.attachmentUrl.isNotBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        OutlinedButton(
                                            onClick = {
                                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(sub.attachmentUrl))) }
                                            },
                                            modifier = Modifier.height(36.dp)
                                        ) {
                                            Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(sub.attachmentName.ifBlank { "Student File" }, maxLines = 1)
                                        }
                                    }
                                    if (sub.teacherFeedback.isNotBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            "Feedback: ${sub.teacherFeedback}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = GkcTealSuccess
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Button(onClick = { onReviewHomework(sub) }) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (sub.status == "REVIEWED") "Update Review" else "Review & Mark Checked")
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    item {
                        SectionHeaderRow(
                            title = "Graded Assignments (${assignments.size})",
                            actionLabel = "+ Create",
                            onAction = onOpenCreateAssignment
                        )
                    }
                    if (assignments.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No assignments published yet",
                                subtitle = "Create graded assignments with deadlines and maximum marks."
                            )
                        }
                    } else {
                        items(assignments, key = { "asg_${it.id}" }) { asg ->
                            val count = assignmentSubs.count { it.assignmentId == asg.id }
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(asg.title, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "${asg.subject} • ${asg.className} (${asg.board}) • Max ${asg.maxMarks} marks • Due: ${asg.dueDateLabel}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(onClick = { onDeleteAssignment(asg.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete assignment", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    Text(asg.description, style = MaterialTheme.typography.bodyMedium)
                                    if (asg.attachmentUrl.isNotBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        OutlinedButton(
                                            onClick = {
                                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(asg.attachmentUrl))) }
                                            },
                                            modifier = Modifier.height(36.dp)
                                        ) {
                                            Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(asg.attachmentName.ifBlank { "Assignment Attachment" })
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text("$count submissions received", style = MaterialTheme.typography.labelMedium, color = GkcTealSuccess)
                                }
                            }
                        }
                    }

                    item {
                        Spacer(Modifier.height(6.dp))
                        SectionHeaderRow(title = "Student Assignment Submissions (${assignmentSubs.size})")
                    }
                    if (assignmentSubs.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No assignment submissions yet",
                                subtitle = "Submitted assignments appear here for marks and feedback."
                            )
                        }
                    } else {
                        items(assignmentSubs, key = { "asgsub_${it.id}" }) { sub ->
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(sub.assignmentTitle, style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "${sub.studentName} (${sub.className}) • ${sub.status}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Button(onClick = { onGradeSubmission(sub) }) {
                                            Text(if (sub.status == "GRADED") "Re-grade" else "Grade")
                                        }
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    Text(sub.answerText, style = MaterialTheme.typography.bodySmall)
                                    if (sub.attachmentUrl.isNotBlank()) {
                                        Spacer(Modifier.height(6.dp))
                                        OutlinedButton(
                                            onClick = {
                                                runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(sub.attachmentUrl))) }
                                            },
                                            modifier = Modifier.height(36.dp)
                                        ) {
                                            Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(sub.attachmentName.ifBlank { "Student File" })
                                        }
                                    }
                                    if (sub.status == "GRADED") {
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            "Marks: ${sub.marksObtained ?: 0} • ${sub.teacherFeedback}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = GkcTealSuccess
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    item {
                        SectionHeaderRow(
                            title = "Online Tests (${exams.size})",
                            actionLabel = "+ Test",
                            onAction = onOpenCreateExam
                        )
                    }
                    if (exams.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No online tests created yet",
                                subtitle = "Create MCQ tests with duration, marks, and class/board scoping."
                            )
                        }
                    } else {
                        items(exams, key = { "texam_${it.id}" }) { exam ->
                            val attemptCount = results.count { it.examId == exam.id }
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(exam.title, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                "${exam.subject} • ${exam.className} (${exam.board}) • ${exam.durationMinutes} min • ${exam.totalMarks} marks",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        IconButton(onClick = { onDeleteExam(exam.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete test", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        FilterChip(
                                            selected = exam.published,
                                            onClick = {
                                                onToggleExamStatus(exam.id, !exam.published, exam.closed, exam.resultsPublished)
                                            },
                                            leadingIcon = {
                                                Icon(
                                                    if (exam.published) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            },
                                            label = { Text(if (exam.published) "Published" else "Draft") }
                                        )
                                        FilterChip(
                                            selected = exam.closed,
                                            onClick = {
                                                onToggleExamStatus(exam.id, exam.published, !exam.closed, exam.resultsPublished)
                                            },
                                            label = { Text(if (exam.closed) "Closed" else "Open") }
                                        )
                                        OutlinedButton(
                                            onClick = { selectedExamForScores = exam },
                                            modifier = Modifier.height(36.dp)
                                        ) {
                                            Text("Scores ($attemptCount)")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    selectedExamForScores?.let { exam ->
        val matchingResults = results.filter { it.examId == exam.id }
        val matchingSubs = examSubs.filter { it.examId == exam.id }
        AlertDialog(
            onDismissRequest = { selectedExamForScores = null },
            title = { Text("Results: ${exam.title}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "${matchingResults.size} evaluated results • ${matchingSubs.size} raw submissions",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (matchingResults.isEmpty()) {
                        Text("No student attempts recorded yet.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        matchingResults.forEach { res ->
                            Card(
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(res.studentName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Score: ${res.score}/${res.totalMarks} (${res.percentage}%)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = GkcTealSuccess
                                    )
                                    Text(res.remarks, style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedExamForScores = null }) { Text("Close") }
            }
        )
    }
}

@Composable
fun TeacherStudentsScreen(
    allStudentsState: UiState<List<StudentProfile>>,
    homeworkSubmissionsState: UiState<List<HomeworkSubmission>>,
    submissionsState: UiState<List<Submission>>,
    resultsState: UiState<List<ExamResult>>,
    onEditStudentProgress: (StudentProfile) -> Unit
) {
    val allStudents = (allStudentsState as? UiState.Success)?.data.orEmpty()
    val hwSubs = (homeworkSubmissionsState as? UiState.Success)?.data.orEmpty()
    val assignmentSubs = (submissionsState as? UiState.Success)?.data.orEmpty()
    val results = (resultsState as? UiState.Success)?.data.orEmpty()

    var searchQuery by remember { mutableStateOf("") }
    var classFilter by remember { mutableStateOf("All") }
    var boardFilter by remember { mutableStateOf("ALL") }
    var inspectingStudent by remember { mutableStateOf<StudentProfile?>(null) }

    val filtered = remember(allStudents, searchQuery, classFilter, boardFilter) {
        allStudents.filter { st ->
            val matchClass = classFilter == "All" || st.className.equals(classFilter, ignoreCase = true)
            val matchBoard = boardFilter == "ALL" || st.board.equals(boardFilter, ignoreCase = true)
            val matchQuery = searchQuery.isBlank() ||
                st.fullName.contains(searchQuery, ignoreCase = true) ||
                st.rollNumber.contains(searchQuery, ignoreCase = true) ||
                st.email.contains(searchQuery, ignoreCase = true) ||
                st.mobileNumber.contains(searchQuery, ignoreCase = true)
            matchClass && matchBoard && matchQuery
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                Text("Students Roster (${filtered.size})", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Search by name or roll number and filter by Class (1–12) & Board",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search student name, roll no, phone...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("teacher_students_search")
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (listOf("ALL") + CoachingCatalog.boardsList).forEach { b ->
                        FilterChip(
                            selected = boardFilter == b,
                            onClick = { boardFilter = b },
                            label = { Text(b) }
                        )
                    }
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(top = 4.dp)
                ) {
                    item {
                        FilterChip(
                            selected = classFilter == "All",
                            onClick = { classFilter = "All" },
                            label = { Text("All Classes") }
                        )
                    }
                    items(CoachingCatalog.classesList) { cls ->
                        FilterChip(
                            selected = classFilter == cls,
                            onClick = { classFilter = cls },
                            label = { Text(cls) }
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateCard(
                    title = "No matching students",
                    subtitle = "Registered students matching your Class/Board filter appear here."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filtered, key = { it.userId }) { st ->
                    val stResults = results.filter { it.studentId == st.userId }
                    val stHw = hwSubs.count { it.studentId == st.userId }
                    val stAsg = assignmentSubs.count { it.studentId == st.userId }
                    val computedAvg = if (stResults.isNotEmpty()) {
                        stResults.map { it.percentage }.average().toInt()
                    } else st.averageScore.toInt()

                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { inspectingStudent = st }
                            .testTag("student_row_${st.userId}")
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(46.dp)
                            ) {
                                if (st.photoUrl.isNotBlank()) {
                                    AsyncImage(
                                        model = st.photoUrl,
                                        contentDescription = st.fullName,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().clip(CircleShape)
                                    )
                                } else {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(Icons.Filled.Person, contentDescription = null, tint = GkcNavy)
                                    }
                                }
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(st.fullName, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${st.className} • ${st.board} • Sec ${st.section}" +
                                        (st.rollNumber.takeIf { it.isNotBlank() }?.let { " • Roll $it" } ?: ""),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    "Att: ${st.attendancePercent}% • Avg: $computedAvg% • HW: $stHw • Assign: $stAsg",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(onClick = { onEditStudentProgress(st) }) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Update")
                            }
                        }
                    }
                }
            }
        }
    }

    inspectingStudent?.let { st ->
        val stHw = hwSubs.filter { it.studentId == st.userId }
        val stAsg = assignmentSubs.filter { it.studentId == st.userId }
        val stRes = results.filter { it.studentId == st.userId }
        AlertDialog(
            onDismissRequest = { inspectingStudent = null },
            title = { Text(st.fullName) },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        "${st.className} • ${st.board} • Sec ${st.section}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text("Roll No: ${st.rollNumber.ifBlank { "Not assigned" }}", style = MaterialTheme.typography.bodySmall)
                    Text("Email: ${st.email}", style = MaterialTheme.typography.bodySmall)
                    Text("Mobile: ${st.mobileNumber.ifBlank { "Not provided" }}", style = MaterialTheme.typography.bodySmall)
                    Text("Parent Contact: ${st.parentContact.ifBlank { "Not provided" }}", style = MaterialTheme.typography.bodySmall)
                    Text("Attendance: ${st.attendancePercent}% • Avg Score: ${st.averageScore}%", style = MaterialTheme.typography.labelMedium)

                    Text("Homework Submissions (${stHw.size})", style = MaterialTheme.typography.titleSmall)
                    stHw.take(5).forEach {
                        Text("• ${it.homeworkTitle} — ${it.status}", style = MaterialTheme.typography.bodySmall)
                    }

                    Text("Assignments (${stAsg.size})", style = MaterialTheme.typography.titleSmall)
                    stAsg.take(5).forEach {
                        val gradeStr = if (it.status == "GRADED") "GRADED (${it.marksObtained ?: 0})" else it.status
                        Text("• ${it.assignmentTitle} — $gradeStr", style = MaterialTheme.typography.bodySmall)
                    }

                    Text("Test Results (${stRes.size})", style = MaterialTheme.typography.titleSmall)
                    stRes.take(5).forEach {
                        Text("• ${it.examTitle}: ${it.score}/${it.totalMarks} (${it.percentage}%)", style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        inspectingStudent = null
                        onEditStudentProgress(st)
                    }
                ) { Text("Update Progress") }
            },
            dismissButton = {
                TextButton(onClick = { inspectingStudent = null }) { Text("Close") }
            }
        )
    }
}
