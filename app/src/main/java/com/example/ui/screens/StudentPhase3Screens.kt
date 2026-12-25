package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Assignment
import com.example.data.ExamResult
import com.example.data.Examination
import com.example.data.Homework
import com.example.data.HomeworkSubmission
import com.example.data.StudentProfile
import com.example.data.Submission
import com.example.data.UserAccount
import com.example.ui.theme.GkcGoldContainer
import com.example.ui.theme.GkcNavy
import com.example.ui.theme.GkcTealSuccess
import com.example.viewmodel.UiState

@Composable
fun StudentHomeworkScreen(
    account: UserAccount,
    homeworkState: UiState<List<Homework>>,
    homeworkSubmissionsState: UiState<List<HomeworkSubmission>>,
    assignmentsState: UiState<List<Assignment>>,
    submissionsState: UiState<List<Submission>>,
    onSubmitHomework: (Homework) -> Unit,
    onSubmitAssignment: (Assignment) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val homeworkList = (homeworkState as? UiState.Success)?.data.orEmpty()
    val hwSubs = (homeworkSubmissionsState as? UiState.Success)?.data.orEmpty()
    val assignments = (assignmentsState as? UiState.Success)?.data.orEmpty()
    val assignmentSubs = (submissionsState as? UiState.Success)?.data.orEmpty()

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
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                    Text("Homework & Assignments", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${account.className} • ${account.board}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                TabRow(selectedTabIndex = selectedTab) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = { Text("Homework (${homeworkList.size})") }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = { Text("Assignments (${assignments.size})") }
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (selectedTab == 0) {
                if (homeworkList.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "No homework assigned",
                            subtitle = "Daily homework for ${account.className} (${account.board}) appears here."
                        )
                    }
                } else {
                    items(homeworkList, key = { "shw_${it.id}" }) { hw ->
                        val mySub = hwSubs.firstOrNull { it.homeworkId == hw.id }
                        val statusLabel = when (mySub?.status) {
                            "REVIEWED" -> "Reviewed"
                            "SUBMITTED" -> "Submitted"
                            else -> "Pending"
                        }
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
                                    Text(
                                        hw.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatusChip(status = statusLabel)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "${hw.subject} • Due: ${hw.dueDateLabel} • By ${hw.teacherName}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(hw.description, style = MaterialTheme.typography.bodyMedium)

                                if (hw.attachmentUrl.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedButton(
                                        onClick = {
                                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(hw.attachmentUrl))) }
                                        },
                                        modifier = Modifier.height(38.dp)
                                    ) {
                                        Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(hw.attachmentName.ifBlank { "Teacher Attachment" })
                                    }
                                }

                                Spacer(Modifier.height(10.dp))
                                if (mySub != null) {
                                    Surface(
                                        color = if (mySub.status == "REVIEWED") {
                                            GkcTealSuccess.copy(alpha = 0.12f)
                                        } else {
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        },
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(
                                                text = if (mySub.status == "REVIEWED") {
                                                    "Reviewed by ${mySub.reviewedBy.ifBlank { "Teacher" }}" +
                                                        (mySub.teacherFeedback.takeIf { it.isNotBlank() }?.let { " • Feedback: $it" } ?: "")
                                                } else {
                                                    "Submitted • Awaiting teacher review"
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (mySub.status == "REVIEWED") GkcTealSuccess else MaterialTheme.colorScheme.onTertiaryContainer
                                            )
                                            if (mySub.attachmentName.isNotBlank()) {
                                                Text(
                                                    "Uploaded: ${mySub.attachmentName}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    FilledTonalButton(
                                        onClick = { onSubmitHomework(hw) },
                                        modifier = Modifier.testTag("submit_homework_${hw.id}")
                                    ) {
                                        Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Submit Homework")
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                if (assignments.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "No assignments yet",
                            subtitle = "Graded assignments for ${account.className} (${account.board}) appear here."
                        )
                    }
                } else {
                    items(assignments, key = { "sasg_${it.id}" }) { asg ->
                        val mySub = assignmentSubs.firstOrNull { it.assignmentId == asg.id }
                        val statusLabel = when (mySub?.status) {
                            "GRADED" -> "Graded"
                            "SUBMITTED" -> "Submitted"
                            else -> "Pending"
                        }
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
                                    Text(
                                        asg.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatusChip(status = statusLabel)
                                }
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "${asg.subject} • Max ${asg.maxMarks} marks • Due: ${asg.dueDateLabel}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(asg.description, style = MaterialTheme.typography.bodyMedium)

                                if (asg.attachmentUrl.isNotBlank()) {
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedButton(
                                        onClick = {
                                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(asg.attachmentUrl))) }
                                        },
                                        modifier = Modifier.height(38.dp)
                                    ) {
                                        Icon(Icons.Filled.AttachFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(asg.attachmentName.ifBlank { "Assignment File" })
                                    }
                                }

                                Spacer(Modifier.height(10.dp))
                                if (mySub != null) {
                                    Surface(
                                        color = if (mySub.status == "GRADED") {
                                            GkcTealSuccess.copy(alpha = 0.12f)
                                        } else {
                                            MaterialTheme.colorScheme.tertiaryContainer
                                        },
                                        shape = MaterialTheme.shapes.small,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(modifier = Modifier.padding(10.dp)) {
                                            Text(
                                                text = if (mySub.status == "GRADED") {
                                                    "Marks: ${mySub.marksObtained ?: 0}/${asg.maxMarks} • ${mySub.teacherFeedback}"
                                                } else {
                                                    "Submitted • Waiting for grading"
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (mySub.status == "GRADED") GkcTealSuccess else MaterialTheme.colorScheme.onTertiaryContainer
                                            )
                                        }
                                    }
                                } else {
                                    FilledTonalButton(
                                        onClick = { onSubmitAssignment(asg) },
                                        modifier = Modifier.testTag("submit_assignment_${asg.id}")
                                    ) {
                                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Submit Assignment")
                                    }
                                }
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
fun StudentResultsScreen(
    account: UserAccount,
    studentProfile: StudentProfile?,
    examsState: UiState<List<Examination>>,
    resultsState: UiState<List<ExamResult>>,
    onTakeExam: (Examination) -> Unit
) {
    val exams = (examsState as? UiState.Success)?.data.orEmpty()
    val results = (resultsState as? UiState.Success)?.data.orEmpty().filter { it.published }

    val subjectAverages = remember(results) {
        results.groupBy { it.subject.ifBlank { "General" } }
            .mapValues { (_, list) -> list.map { it.percentage }.average().toInt() }
            .toList()
            .sortedByDescending { it.second }
    }

    val overallAvg = if (results.isNotEmpty()) {
        results.map { it.percentage }.average().toInt()
    } else (studentProfile?.averageScore ?: 0L).toInt()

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
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                Text("Tests & Results", style = MaterialTheme.typography.headlineSmall)
                Text(
                    "${account.className} • ${account.board} • Subject-wise Performance & Online Tests",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Academic Summary Banner
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = GkcNavy),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceAround
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${studentProfile?.attendancePercent ?: 95}%", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                            Text("Attendance", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("$overallAvg%", style = MaterialTheme.typography.headlineSmall, color = GkcGoldContainer)
                            Text("Overall Avg", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${results.size}", style = MaterialTheme.typography.headlineSmall, color = Color.White)
                            Text("Tests Taken", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.8f))
                        }
                    }
                }
            }

            // 2. Subject-Wise Performance
            if (subjectAverages.isNotEmpty()) {
                item { SectionHeaderRow(title = "Subject-Wise Performance") }
                items(subjectAverages, key = { "subjperf_${it.first}" }) { (subj, pct) ->
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(subj, style = MaterialTheme.typography.titleSmall)
                                Text("$pct%", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                            }
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { (pct / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                        }
                    }
                }
            }

            // 3. Online Tests Available to Attempt
            item { SectionHeaderRow(title = "Online Tests (${exams.size})") }
            if (exams.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No tests published yet",
                        subtitle = "Online tests for ${account.className} (${account.board}) appear here."
                    )
                }
            } else {
                items(exams, key = { "sexam_${it.id}" }) { exam ->
                    val myAttempt = results.firstOrNull { it.examId == exam.id }
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Quiz, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(exam.title, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "${exam.subject} • ${exam.durationMinutes} min • ${exam.totalMarks} marks",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (myAttempt != null) {
                                    Text(
                                        "Score: ${myAttempt.score}/${myAttempt.totalMarks} (${myAttempt.percentage}%)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = GkcTealSuccess
                                    )
                                }
                            }
                            Button(
                                onClick = { onTakeExam(exam) },
                                enabled = !exam.closed,
                                modifier = Modifier.testTag("results_take_exam_${exam.id}")
                            ) {
                                Text(
                                    when {
                                        exam.closed -> "Closed"
                                        myAttempt == null -> "Start"
                                        else -> "Retake"
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 4. Scorecards & Progress Reports
            item { SectionHeaderRow(title = "Published Scorecards (${results.size})") }
            if (results.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No test results yet",
                        subtitle = "Complete an online test to see your detailed scorecard."
                    )
                }
            } else {
                items(results, key = { "sres_${it.id}" }) { res ->
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(res.examTitle, style = MaterialTheme.typography.titleSmall)
                                    Text(res.subject, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                }
                                Text(
                                    "${res.score}/${res.totalMarks} (${res.percentage}%)",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = GkcTealSuccess
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { (res.percentage / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            if (res.remarks.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    res.remarks,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(20.dp)) }
        }
    }
}

@Composable
private fun StatusChip(status: String) {
    val (bg, fg) = when (status) {
        "Reviewed", "Graded" -> GkcTealSuccess.copy(alpha = 0.14f) to GkcTealSuccess
        "Submitted" -> Color(0xFFE3F2FD) to GkcNavy
        else -> Color(0xFFFFF3CD) to Color(0xFF8A5A00)
    }
    Surface(shape = RoundedCornerShape(8.dp), color = bg) {
        Text(
            text = status,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            color = fg,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}
