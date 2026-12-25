package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AdminSettings
import com.example.data.AiConfig
import com.example.data.AiUsage
import com.example.data.AppSetting
import com.example.data.Assignment
import com.example.data.CoachingCatalog
import com.example.data.CoachingClass
import com.example.data.ExamQuestion
import com.example.data.Examination
import com.example.data.FirebaseStorageHelper
import com.example.data.Homework
import com.example.data.HomeworkSubmission
import com.example.data.NotificationItem
import com.example.data.StorageFolder
import com.example.data.StudentProfile
import com.example.data.SubjectItem
import com.example.data.Submission
import com.example.data.TeacherWhitelist
import com.example.data.UserAccount
import com.example.ui.theme.GkcTealSuccess
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun TakeExamDialog(
    exam: Examination,
    onDismiss: () -> Unit,
    onSubmit: (Map<Int, Int>) -> Unit
) {
    val answers = remember { mutableStateMapOf<Int, Int>() }
    var remainingSeconds by remember(exam.id) { mutableIntStateOf((exam.durationMinutes * 60L).toInt().coerceAtLeast(60)) }

    LaunchedEffect(exam.id) {
        while (remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds -= 1
        }
        onSubmit(answers.toMap())
    }

    val mins = remainingSeconds / 60
    val secs = remainingSeconds % 60

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(exam.title)
                Text(
                    "Time left: %02d:%02d • ${exam.subject}".format(mins, secs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                exam.questions.forEachIndexed { qIdx, q ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("Q${qIdx + 1}. ${q.question} (${q.marks}m)", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(6.dp))
                            q.options.forEachIndexed { optIdx, opt ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    RadioButton(
                                        selected = answers[qIdx] == optIdx,
                                        onClick = { answers[qIdx] = optIdx }
                                    )
                                    Text(opt, style = MaterialTheme.typography.bodyMedium)
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(answers.toMap()) },
                modifier = Modifier.testTag("submit_exam_btn")
            ) { Text("Submit Exam") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Exit") }
        }
    )
}

@Composable
fun SubmitHomeworkDialog(
    title: String,
    instructions: String,
    onDismiss: () -> Unit,
    onSubmit: (answerText: String, attachmentName: String, attachmentUrl: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var answerText by remember { mutableStateOf("") }
    var attachmentName by remember { mutableStateOf("") }
    var attachmentUrl by remember { mutableStateOf("") }
    var uploading by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0f) }
    var uploadMsg by remember { mutableStateOf<String?>(null) }

    val handlePickedUri: (Uri, String) -> Unit = { uri, fallbackMime ->
        val resolvedName = queryFileName(context, uri) ?: "submission_file"
        val mime = context.contentResolver.getType(uri) ?: fallbackMime
        uploading = true
        uploadMsg = null
        scope.launch {
            FirebaseStorageHelper.uploadFile(
                context = context,
                uri = uri,
                folder = StorageFolder.STUDENT_SUBMISSIONS,
                mimeType = mime,
                fileName = resolvedName,
                onProgress = { progress = it }
            ).onSuccess { res ->
                attachmentName = resolvedName
                attachmentUrl = res.downloadUrl
                uploadMsg = "Uploaded: $resolvedName"
            }.onFailure { err ->
                uploadMsg = err.localizedMessage ?: "Upload failed"
            }
            uploading = false
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) handlePickedUri(uri, "application/pdf")
    }
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) handlePickedUri(uri, "image/jpeg")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Submit: $title") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(instructions, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = answerText,
                    onValueChange = { answerText = it },
                    label = { Text("Your Answer / Solution Notes") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                if (uploading) {
                    LinearProgressIndicator(
                        progress = { if (progress > 0f) progress else 0.4f },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (!uploadMsg.isNullOrBlank()) {
                    Text(
                        uploadMsg.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (uploadMsg!!.startsWith("Uploaded")) GkcTealSuccess else MaterialTheme.colorScheme.error
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { pdfPicker.launch(arrayOf("application/pdf", "text/plain")) },
                        enabled = !uploading,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Attach PDF", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        enabled = !uploading,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Attach Photo", maxLines = 1)
                    }
                }
                OutlinedTextField(
                    value = attachmentUrl,
                    onValueChange = { attachmentUrl = it },
                    label = { Text("Attachment URL (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(answerText, attachmentName, attachmentUrl) },
                enabled = !uploading && answerText.trim().isNotEmpty()
            ) { Text(if (uploading) "Uploading..." else "Submit") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ReviewHomeworkDialog(
    submission: HomeworkSubmission,
    onDismiss: () -> Unit,
    onReview: (feedback: String) -> Unit
) {
    var feedback by remember { mutableStateOf(submission.teacherFeedback) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Review: ${submission.studentName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(submission.homeworkTitle, style = MaterialTheme.typography.labelLarge)
                Text(submission.answerText, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = feedback,
                    onValueChange = { feedback = it },
                    label = { Text("Teacher Feedback (Optional)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onReview(feedback) }) {
                Text("Mark Reviewed")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun GradeSubmissionDialog(
    submission: Submission,
    onDismiss: () -> Unit,
    onGrade: (marks: Long, feedback: String) -> Unit
) {
    var marksText by remember { mutableStateOf((submission.marksObtained ?: 10L).toString()) }
    var feedback by remember { mutableStateOf(submission.teacherFeedback) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Grade ${submission.studentName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(submission.assignmentTitle, style = MaterialTheme.typography.labelLarge)
                Text(submission.answerText, style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = marksText,
                    onValueChange = { marksText = it.filter(Char::isDigit) },
                    label = { Text("Marks Obtained") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = feedback,
                    onValueChange = { feedback = it },
                    label = { Text("Teacher Feedback") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onGrade(marksText.toLongOrNull() ?: 0L, feedback) }) {
                Text("Save Grade")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun EditStudentProgressDialog(
    student: StudentProfile,
    onDismiss: () -> Unit,
    onSave: (roll: String, attendance: Long, avgScore: Long, cls: String, board: String, sec: String) -> Unit
) {
    var roll by remember { mutableStateOf(student.rollNumber) }
    var attendance by remember { mutableStateOf(student.attendancePercent.toString()) }
    var avgScore by remember { mutableStateOf(student.averageScore.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Progress: ${student.fullName}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(value = roll, onValueChange = { roll = it }, label = { Text("Roll Number") })
                OutlinedTextField(
                    value = attendance,
                    onValueChange = { attendance = it.filter(Char::isDigit) },
                    label = { Text("Attendance % (0-100)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedTextField(
                    value = avgScore,
                    onValueChange = { avgScore = it.filter(Char::isDigit) },
                    label = { Text("Average Score % (0-100)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        roll,
                        (attendance.toLongOrNull() ?: 90L).coerceIn(0L, 100L),
                        (avgScore.toLongOrNull() ?: 0L).coerceIn(0L, 100L),
                        student.className,
                        student.board,
                        student.section
                    )
                }
            ) { Text("Update") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun CreateHomeworkDialog(
    onDismiss: () -> Unit,
    onCreate: (title: String, desc: String, cls: String, board: String, subj: String, due: String, attachName: String, attachUrl: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var cls by remember { mutableStateOf("Class 10") }
    var board by remember { mutableStateOf("CBSE") }
    var subj by remember { mutableStateOf("Mathematics") }
    var due by remember { mutableStateOf("Tomorrow, 5 PM") }
    var attachName by remember { mutableStateOf("") }
    var attachUrl by remember { mutableStateOf("") }
    var uploading by remember { mutableStateOf(false) }
    var uploadMsg by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val resolved = queryFileName(context, uri) ?: "homework_sheet.pdf"
            val mime = context.contentResolver.getType(uri) ?: "application/pdf"
            uploading = true
            scope.launch {
                FirebaseStorageHelper.uploadFile(context, uri, StorageFolder.HOMEWORK, mime, resolved)
                    .onSuccess {
                        attachName = resolved
                        attachUrl = it.downloadUrl
                        uploadMsg = "Attached: $resolved"
                    }
                    .onFailure { uploadMsg = it.localizedMessage }
                uploading = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Homework") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Homework Title") })
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Instructions") }, minLines = 2)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CoachingCatalog.classesList) { c ->
                        FilterChip(selected = cls == c, onClick = { cls = c }, label = { Text(c) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (CoachingCatalog.boardsList + "BOTH").forEach { b ->
                        FilterChip(selected = board == b, onClick = { board = b }, label = { Text(b) })
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CoachingCatalog.subjectsList) { s ->
                        FilterChip(selected = subj == s, onClick = { subj = s }, label = { Text(s) })
                    }
                }
                OutlinedTextField(value = due, onValueChange = { due = it }, label = { Text("Due Date") })
                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("application/pdf", "image/*", "text/plain")) },
                    enabled = !uploading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.AttachFile, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (uploading) "Uploading..." else "Attach PDF or Image (Optional)")
                }
                if (!uploadMsg.isNullOrBlank()) {
                    Text(uploadMsg.orEmpty(), style = MaterialTheme.typography.labelSmall, color = GkcTealSuccess)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title, desc, cls, board, subj, due, attachName, attachUrl) },
                enabled = !uploading && title.trim().length >= 2 && desc.trim().length >= 2
            ) { Text("Create Homework") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun CreateAssignmentDialog(
    onDismiss: () -> Unit,
    onCreate: (title: String, desc: String, cls: String, board: String, subj: String, due: String, marks: Long, attachName: String, attachUrl: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var cls by remember { mutableStateOf("Class 10") }
    var board by remember { mutableStateOf("CBSE") }
    var subj by remember { mutableStateOf("Mathematics") }
    var due by remember { mutableStateOf("Friday, 5 PM") }
    var marks by remember { mutableStateOf("20") }
    var attachName by remember { mutableStateOf("") }
    var attachUrl by remember { mutableStateOf("") }
    var uploading by remember { mutableStateOf(false) }
    var uploadMsg by remember { mutableStateOf<String?>(null) }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val resolved = queryFileName(context, uri) ?: "assignment_file.pdf"
            val mime = context.contentResolver.getType(uri) ?: "application/pdf"
            uploading = true
            scope.launch {
                FirebaseStorageHelper.uploadFile(context, uri, StorageFolder.ASSIGNMENTS, mime, resolved)
                    .onSuccess {
                        attachName = resolved
                        attachUrl = it.downloadUrl
                        uploadMsg = "Attached: $resolved"
                    }
                    .onFailure { uploadMsg = it.localizedMessage }
                uploading = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Publish Graded Assignment") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") })
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Instructions") }, minLines = 2)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CoachingCatalog.classesList) { c ->
                        FilterChip(selected = cls == c, onClick = { cls = c }, label = { Text(c) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (CoachingCatalog.boardsList + "BOTH").forEach { b ->
                        FilterChip(selected = board == b, onClick = { board = b }, label = { Text(b) })
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CoachingCatalog.subjectsList) { s ->
                        FilterChip(selected = subj == s, onClick = { subj = s }, label = { Text(s) })
                    }
                }
                OutlinedTextField(value = due, onValueChange = { due = it }, label = { Text("Deadline") })
                OutlinedTextField(
                    value = marks,
                    onValueChange = { marks = it.filter(Char::isDigit) },
                    label = { Text("Max Marks") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                OutlinedButton(
                    onClick = { filePicker.launch(arrayOf("application/pdf", "image/*", "text/plain")) },
                    enabled = !uploading,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.AttachFile, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (uploading) "Uploading..." else "Attach PDF or Image (Optional)")
                }
                if (!uploadMsg.isNullOrBlank()) {
                    Text(uploadMsg.orEmpty(), style = MaterialTheme.typography.labelSmall, color = GkcTealSuccess)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title, desc, cls, board, subj, due, marks.toLongOrNull() ?: 20L, attachName, attachUrl) },
                enabled = !uploading && title.trim().length >= 2 && desc.trim().length >= 2
            ) { Text("Publish") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun CreateExaminationDialog(
    onDismiss: () -> Unit,
    onCreate: (title: String, subj: String, cls: String, board: String, duration: Long, questions: List<ExamQuestion>) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var subj by remember { mutableStateOf("Science") }
    var cls by remember { mutableStateOf("Class 10") }
    var board by remember { mutableStateOf("CBSE") }
    var duration by remember { mutableStateOf("15") }
    var qPrompt by remember { mutableStateOf("") }
    var optA by remember { mutableStateOf("") }
    var optB by remember { mutableStateOf("") }
    var optC by remember { mutableStateOf("") }
    var optD by remember { mutableStateOf("") }
    var correctIdx by remember { mutableIntStateOf(0) }
    var questions by remember { mutableStateOf<List<ExamQuestion>>(emptyList()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Create Online Examination") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Exam Title") })
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CoachingCatalog.classesList) { c ->
                        FilterChip(selected = cls == c, onClick = { cls = c }, label = { Text(c) })
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CoachingCatalog.subjectsList) { s ->
                        FilterChip(selected = subj == s, onClick = { subj = s }, label = { Text(s) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CoachingCatalog.boardsList.forEach { b ->
                        FilterChip(selected = board == b, onClick = { board = b }, label = { Text(b) })
                    }
                }
                OutlinedTextField(
                    value = duration,
                    onValueChange = { duration = it.filter(Char::isDigit) },
                    label = { Text("Duration (Minutes)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )

                Text("Added Questions: ${questions.size}", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(value = qPrompt, onValueChange = { qPrompt = it }, label = { Text("Question Text") })
                OutlinedTextField(value = optA, onValueChange = { optA = it }, label = { Text("Option A") })
                OutlinedTextField(value = optB, onValueChange = { optB = it }, label = { Text("Option B") })
                OutlinedTextField(value = optC, onValueChange = { optC = it }, label = { Text("Option C") })
                OutlinedTextField(value = optD, onValueChange = { optD = it }, label = { Text("Option D") })
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("A", "B", "C", "D").forEachIndexed { idx, lbl ->
                        FilterChip(
                            selected = correctIdx == idx,
                            onClick = { correctIdx = idx },
                            label = { Text("Ans: $lbl") }
                        )
                    }
                }
                OutlinedButton(
                    onClick = {
                        val opts = listOf(optA, optB, optC, optD).filter { it.isNotBlank() }
                        if (qPrompt.isNotBlank() && opts.size >= 2) {
                            questions = questions + ExamQuestion(
                                question = qPrompt.trim(),
                                options = opts,
                                correctIndex = correctIdx.coerceAtMost(opts.size - 1).toLong(),
                                marks = 2L
                            )
                            qPrompt = ""; optA = ""; optB = ""; optC = ""; optD = ""
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("+ Add Question to Test") }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(title, subj, cls, board, duration.toLongOrNull() ?: 15L, questions) },
                enabled = title.trim().length >= 2 && questions.isNotEmpty()
            ) { Text("Publish Exam") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun CreateAnnouncementDialog(
    onDismiss: () -> Unit,
    onPublish: (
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
    ) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("GENERAL") }
    var targetClass by remember { mutableStateOf("All") }
    var targetBoard by remember { mutableStateOf("ALL") }
    var urgent by remember { mutableStateOf(false) }
    var noticeDate by remember { mutableStateOf("") }
    var attachmentUrl by remember { mutableStateOf("") }
    var attachmentName by remember { mutableStateOf("") }
    var published by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Post Official Notice") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Notice Title") },
                    modifier = Modifier.fillMaxWidth().testTag("notice_title_input")
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it },
                    label = { Text("Description / Message") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("notice_message_input")
                )
                Text("Category", style = MaterialTheme.typography.labelSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(CoachingCatalog.announcementCategories) { (code, label) ->
                        FilterChip(selected = category == code, onClick = { category = code }, label = { Text(label) })
                    }
                }
                Text("Target Class", style = MaterialTheme.typography.labelSmall)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(selected = targetClass == "All", onClick = { targetClass = "All" }, label = { Text("All") })
                    }
                    items(CoachingCatalog.classesList) { c ->
                        FilterChip(selected = targetClass == c, onClick = { targetClass = c }, label = { Text(c) })
                    }
                }
                Text("Target Board", style = MaterialTheme.typography.labelSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("ALL", "CBSE", "BSEB").forEach { b ->
                        FilterChip(selected = targetBoard == b, onClick = { targetBoard = b }, label = { Text(b) })
                    }
                }
                OutlinedTextField(
                    value = noticeDate,
                    onValueChange = { noticeDate = it },
                    label = { Text("Notice Date (Optional, e.g. 25 Dec 2026)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = attachmentName,
                    onValueChange = { attachmentName = it },
                    label = { Text("Attachment Label (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = attachmentUrl,
                    onValueChange = { attachmentUrl = it },
                    label = { Text("Attachment URL (Optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Mark as Urgent", modifier = Modifier.weight(1f))
                    Switch(checked = urgent, onCheckedChange = { urgent = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Publish Immediately", modifier = Modifier.weight(1f))
                    Switch(checked = published, onCheckedChange = { published = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onPublish(
                        title, message, category, targetClass, targetBoard,
                        if (urgent) "URGENT" else "NORMAL",
                        noticeDate, attachmentUrl, attachmentName, published
                    )
                },
                enabled = title.trim().length >= 2 && message.trim().length >= 2,
                modifier = Modifier.testTag("publish_notice_confirm_btn")
            ) { Text(if (published) "Publish" else "Save Draft") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
fun ClassesSubjectsDialog(
    classes: List<CoachingClass>,
    subjects: List<SubjectItem>,
    teacherName: String,
    onCreateClass: (String, String, String, String, String) -> Unit,
    onDeleteClass: (String) -> Unit,
    onCreateSubject: (String, String, String, String) -> Unit,
    onDeleteSubject: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var className by remember { mutableStateOf("Class 10") }
    var board by remember { mutableStateOf("BOTH") }
    var schedule by remember { mutableStateOf("Mon-Sat 4:00 PM") }
    var subjectName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Manage Classes & Subjects") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Add Class Batch", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(value = className, onValueChange = { className = it }, label = { Text("Class (e.g. Class 10)") })
                OutlinedTextField(value = schedule, onValueChange = { schedule = it }, label = { Text("Batch Timing") })
                Button(onClick = { onCreateClass(className, board, "A", schedule, "Gyan Kunj Batch") }) {
                    Text("Add Class")
                }
                classes.forEach { c ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("${c.name} (${c.board}) • ${c.schedule}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        IconButton(onClick = { onDeleteClass(c.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete class")
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                Text("Add Subject", style = MaterialTheme.typography.titleSmall)
                OutlinedTextField(value = subjectName, onValueChange = { subjectName = it }, label = { Text("Subject Name") })
                Button(
                    onClick = {
                        if (subjectName.isNotBlank()) {
                            onCreateSubject(subjectName, className, "CBSE", teacherName)
                            subjectName = ""
                        }
                    }
                ) { Text("Add Subject") }
                subjects.forEach { s ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Text("${s.name} • ${s.className}", modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
                        IconButton(onClick = { onDeleteSubject(s.id) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete subject")
                        }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Done") } }
    )
}

@Composable
fun NotificationsDialog(
    notifications: List<NotificationItem>,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: (List<String>) -> Unit = {},
    onOpenFullCenter: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val unreadIds = notifications.filter { !it.read }.map { it.id }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Notifications (${unreadIds.size} unread)") },
        text = {
            if (notifications.isEmpty()) {
                Text("No notifications yet.")
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (unreadIds.isNotEmpty()) {
                        OutlinedButton(
                            onClick = { onMarkAllRead(unreadIds) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Mark All as Read")
                        }
                    }
                    notifications.take(15).forEach { n ->
                        Card(
                            onClick = { onMarkRead(n.id) },
                            colors = CardDefaults.cardColors(
                                containerColor = if (n.read) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(n.title, style = MaterialTheme.typography.titleSmall)
                                Text(n.body, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onDismiss()
                onOpenFullCenter()
            }) { Text("Open Center") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
fun AdminConsoleDialog(
    whitelist: List<TeacherWhitelist>,
    students: List<StudentProfile>,
    users: List<UserAccount>,
    appSettings: AppSetting,
    adminSettings: AdminSettings,
    aiConfig: AiConfig,
    allAiUsage: List<AiUsage>,
    onSaveWhitelistSlot: (slotId: String, email: String, uid: String, phone: String, name: String, subj: String, qual: String, desig: String, status: String, active: Boolean) -> Unit,
    onRemoveWhitelistSlot: (String) -> Unit,
    onSaveAdminAllowlist: (adminEmails: List<String>, adminUids: List<String>) -> Unit,
    onSaveSettings: (name: String, tagline: String, address: String, phone: String, email: String, schedule: String, officeHours: String, locationVerified: Boolean, admissionOpen: Boolean, lang: String) -> Unit,
    onSaveAiConfig: (enabled: Boolean, disabledClasses: List<String>, activeModel: String, fallbackModel: String, dailyLimit: Long, allowImages: Boolean, allowPdf: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }

    // Whitelist editor state
    val firstSlot = whitelist.firstOrNull { it.slotId == "slot_1" }
    var slotId by remember { mutableStateOf("slot_1") }
    var teacherEmail by remember { mutableStateOf(firstSlot?.teacherEmail ?: CoachingCatalog.ADMIN_EMAIL) }
    var teacherUid by remember { mutableStateOf(firstSlot?.teacherUid.orEmpty()) }
    var teacherPhone by remember { mutableStateOf(firstSlot?.teacherPhone ?: "+919905323709") }
    var teacherName by remember { mutableStateOf(firstSlot?.fullName ?: "Teacher 1 (Lead Faculty)") }
    var teacherSubj by remember { mutableStateOf(firstSlot?.subject ?: "Mathematics & Science") }
    var teacherQual by remember { mutableStateOf(firstSlot?.qualification ?: "Senior Faculty") }
    var teacherDesig by remember { mutableStateOf(firstSlot?.designation ?: "Lead Faculty") }
    var slotStatus by remember { mutableStateOf(firstSlot?.status ?: "ACTIVE") }

    // Admin allowlist editor state
    var adminEmailsText by remember(adminSettings) {
        mutableStateOf(
            adminSettings.adminEmails.ifEmpty { listOf(CoachingCatalog.ADMIN_EMAIL) }.joinToString(", ")
        )
    }
    var adminUidsText by remember(adminSettings) {
        mutableStateOf(adminSettings.adminUids.joinToString(", "))
    }

    // Settings editor state
    var instName by remember { mutableStateOf(appSettings.instituteName) }
    var instTagline by remember { mutableStateOf(appSettings.tagline) }
    var instAddr by remember { mutableStateOf(appSettings.address) }
    var instPhone by remember { mutableStateOf(appSettings.contactPhone) }
    var instEmail by remember { mutableStateOf(appSettings.contactEmail) }
    var weeklySched by remember { mutableStateOf(appSettings.weeklyTestSchedule) }
    var officeHours by remember { mutableStateOf(appSettings.officeHours) }
    var locationVerified by remember { mutableStateOf(appSettings.locationVerified) }
    var admissionOpen by remember { mutableStateOf(appSettings.admissionOpen) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("GKC Admin Console") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(selected = selectedTab == 0, onClick = { selectedTab = 0 }, label = { Text("5 Teachers") })
                    }
                    item {
                        FilterChip(selected = selectedTab == 1, onClick = { selectedTab = 1 }, label = { Text("Admins") })
                    }
                    item {
                        FilterChip(selected = selectedTab == 2, onClick = { selectedTab = 2 }, label = { Text("Activity") })
                    }
                    item {
                        FilterChip(selected = selectedTab == 3, onClick = { selectedTab = 3 }, label = { Text("Settings") })
                    }
                    item {
                        FilterChip(selected = selectedTab == 4, onClick = { selectedTab = 4 }, label = { Text("GKC AI") })
                    }
                }

                when (selectedTab) {
                    0 -> {
                        val activeCount = whitelist.count { it.active && it.status == "ACTIVE" }
                        Text(
                            "5 Teacher Slots ($activeCount Active / ${whitelist.size} Configured):",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Text(
                            "Teachers are verified strictly via Admin-assigned Google Email or Google UID (never phone number or student signup alone).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(CoachingCatalog.teacherSlots) { s ->
                                FilterChip(
                                    selected = slotId == s,
                                    onClick = {
                                        slotId = s
                                        whitelist.firstOrNull { it.slotId == s }?.let { existing ->
                                            teacherEmail = existing.teacherEmail
                                            teacherUid = existing.teacherUid
                                            teacherPhone = existing.teacherPhone
                                            teacherName = existing.fullName
                                            teacherSubj = existing.subject
                                            teacherQual = existing.qualification
                                            teacherDesig = existing.designation
                                            slotStatus = existing.status
                                        }
                                    },
                                    label = { Text(s.replace("_", " ").uppercase()) }
                                )
                            }
                        }

                        if (users.isNotEmpty()) {
                            Text("Quick-fill from Signed-In Accounts:", style = MaterialTheme.typography.labelSmall)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(users.take(10), key = { "pick_${it.userId}" }) { u ->
                                    FilterChip(
                                        selected = (teacherUid.isNotBlank() && teacherUid == u.userId) ||
                                            (teacherEmail.isNotBlank() && teacherEmail.equals(u.email, ignoreCase = true)),
                                        onClick = {
                                            if (u.email.isNotBlank()) teacherEmail = u.email
                                            if (u.userId.isNotBlank()) teacherUid = u.userId
                                            if (teacherName.contains("RESERVED", ignoreCase = true) || teacherName.isBlank()) {
                                                teacherName = u.fullName
                                            }
                                        },
                                        label = { Text(u.fullName.ifBlank { u.email.ifBlank { u.userId.take(8) } }) }
                                    )
                                }
                            }
                        }

                        OutlinedTextField(value = teacherName, onValueChange = { teacherName = it }, label = { Text("Teacher / Slot Name") })
                        OutlinedTextField(
                            value = teacherEmail,
                            onValueChange = { teacherEmail = it },
                            label = { Text("Verified Google Email") }
                        )
                        OutlinedTextField(
                            value = teacherUid,
                            onValueChange = { teacherUid = it },
                            label = { Text("Teacher Google UID (Optional if Email set)") }
                        )
                        OutlinedTextField(
                            value = teacherPhone,
                            onValueChange = { teacherPhone = it },
                            label = { Text("Display Mobile (+91..., Reference Only)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone)
                        )
                        OutlinedTextField(value = teacherSubj, onValueChange = { teacherSubj = it }, label = { Text("Subject") })
                        OutlinedTextField(value = teacherQual, onValueChange = { teacherQual = it }, label = { Text("Qualification") })
                        OutlinedTextField(value = teacherDesig, onValueChange = { teacherDesig = it }, label = { Text("Designation") })

                        Text("Slot Status", style = MaterialTheme.typography.labelMedium)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(
                                listOf(
                                    "ACTIVE" to "Active",
                                    "PENDING_CONFIRMATION" to "Pending",
                                    "RESERVED_NOT_CONFIGURED" to "Reserved"
                                )
                            ) { (code, lbl) ->
                                FilterChip(
                                    selected = slotStatus == code,
                                    onClick = { slotStatus = code },
                                    label = { Text(lbl) }
                                )
                            }
                        }

                        Button(
                            onClick = {
                                onSaveWhitelistSlot(
                                    slotId, teacherEmail, teacherUid, teacherPhone, teacherName,
                                    teacherSubj, teacherQual, teacherDesig,
                                    slotStatus, slotStatus == "ACTIVE"
                                )
                            },
                            enabled = teacherName.trim().length >= 2 &&
                                (slotStatus != "ACTIVE" || teacherEmail.contains("@") || teacherUid.trim().length >= 6),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Save $slotId") }

                        whitelist.forEach { slot ->
                            Card(
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${slot.slotId}: ${slot.fullName}", style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            listOf(
                                                slot.teacherEmail,
                                                slot.teacherUid.takeIf { it.isNotBlank() }?.let { "UID:${it.take(8)}..." },
                                                slot.teacherPhone
                                            ).filterNotNull().filter { it.isNotBlank() }.joinToString(" • ")
                                                .ifBlank { "No Google email/UID assigned" },
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                        Text(
                                            when {
                                                slot.status == "RESERVED_NOT_CONFIGURED" -> "RESERVED - NOT CONFIGURED"
                                                slot.status == "PENDING_CONFIRMATION" -> "PENDING CONFIRMATION (Inactive)"
                                                slot.claimedByUid.isNotBlank() -> "ACTIVE • Claimed"
                                                else -> "ACTIVE • Ready for Google Teacher Login"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (slot.active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                        )
                                    }
                                    IconButton(onClick = { onRemoveWhitelistSlot(slot.slotId) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Revoke slot")
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        Text("Administrator Google Allowlist", style = MaterialTheme.typography.titleSmall)
                        Text(
                            "Authorized contact: ${CoachingCatalog.ADMIN_PHONE}. Phone number alone NEVER grants admin access—only verified Google emails or Google UIDs listed here are allowed.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        OutlinedTextField(
                            value = adminEmailsText,
                            onValueChange = { adminEmailsText = it },
                            label = { Text("Approved Admin Google Emails (comma-separated)") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = adminUidsText,
                            onValueChange = { adminUidsText = it },
                            label = { Text("Approved Admin Google UIDs (comma-separated)") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                val parsedEmails = adminEmailsText.split(",", "\n")
                                    .map { it.trim().lowercase() }
                                    .filter { it.contains("@") }
                                    .distinct()
                                val parsedUids = adminUidsText.split(",", "\n")
                                    .map { it.trim() }
                                    .filter { it.isNotBlank() }
                                    .distinct()
                                onSaveAdminAllowlist(parsedEmails, parsedUids)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Save Admin Allowlist") }
                    }

                    2 -> {
                        Text("System Activity Overview", style = MaterialTheme.typography.titleSmall)
                        Text("Total Registered Accounts: ${users.size}", style = MaterialTheme.typography.bodyMedium)
                        Text("Active Students: ${students.size}", style = MaterialTheme.typography.bodyMedium)
                        Text("Authorized Teacher Slots: ${whitelist.size} / 5", style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(6.dp))
                        students.take(10).forEach { st ->
                            Text(
                                "• ${st.fullName} (${st.className}, ${st.board}) — ${st.mobileNumber.ifBlank { st.email }}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    3 -> {
                        OutlinedTextField(value = instName, onValueChange = { instName = it }, label = { Text("Institute Name") })
                        OutlinedTextField(value = instTagline, onValueChange = { instTagline = it }, label = { Text("Tagline") })
                        OutlinedTextField(value = instAddr, onValueChange = { instAddr = it }, label = { Text("Address") })
                        OutlinedTextField(value = instPhone, onValueChange = { instPhone = it }, label = { Text("Contact Phone") })
                        OutlinedTextField(value = instEmail, onValueChange = { instEmail = it }, label = { Text("Contact Email") })
                        OutlinedTextField(value = weeklySched, onValueChange = { weeklySched = it }, label = { Text("Weekly Test Schedule") })
                        OutlinedTextField(value = officeHours, onValueChange = { officeHours = it }, label = { Text("Office Hours") })
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Location Verified on Maps", modifier = Modifier.weight(1f))
                            Switch(checked = locationVerified, onCheckedChange = { locationVerified = it })
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Admissions Open", modifier = Modifier.weight(1f))
                            Switch(checked = admissionOpen, onCheckedChange = { admissionOpen = it })
                        }
                        Button(
                            onClick = {
                                onSaveSettings(
                                    instName, instTagline, instAddr, instPhone, instEmail,
                                    weeklySched, officeHours, locationVerified, admissionOpen, appSettings.defaultLanguage
                                )
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Save Institute Settings") }
                    }

                    4 -> {
                        AdminAiConfigSection(
                            aiConfig = aiConfig,
                            allAiUsage = allAiUsage,
                            onSaveAiConfig = onSaveAiConfig
                        )
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}
