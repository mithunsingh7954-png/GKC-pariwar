package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.AdminActivityLog
import com.example.data.AiConfig
import com.example.data.AiUsage
import com.example.data.Announcement
import com.example.data.AppSetting
import com.example.data.Assignment
import com.example.data.CoachingCatalog
import com.example.data.FirebaseStorageHelper
import com.example.data.Homework
import com.example.data.HomeworkSubmission
import com.example.data.NotificationHistoryRecord
import com.example.data.StorageFolder
import com.example.data.StudentProfile
import com.example.data.StudyMaterial
import com.example.data.Submission
import com.example.data.TeacherProfile
import com.example.data.TeacherWhitelist
import com.example.ui.theme.GkcNavy
import com.example.ui.theme.GkcTealSuccess
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AdminSettingsTab(
    appSettings: AppSetting,
    aiConfig: AiConfig,
    allAiUsage: List<AiUsage>,
    onSaveSettings: (
        instituteName: String, tagline: String, address: String, phone: String, email: String,
        schedule: String, officeHours: String, locationVerified: Boolean, admissionOpen: Boolean,
        lang: String, appName: String, logoUrl: String, aboutText: String,
        admissionInfo: String, importantNotice: String
    ) -> Unit,
    onSaveAiConfig: (
        enabled: Boolean, disabledClasses: List<String>, activeModel: String,
        fallbackModel: String, dailyLimit: Long, allowImages: Boolean, allowPdf: Boolean
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var instName by remember(appSettings) { mutableStateOf(appSettings.instituteName) }
    var appName by remember(appSettings) { mutableStateOf(appSettings.appName.ifBlank { CoachingCatalog.APP_BRAND }) }
    var logoUrl by remember(appSettings) { mutableStateOf(appSettings.logoUrl) }
    var tagline by remember(appSettings) { mutableStateOf(appSettings.tagline) }
    var address by remember(appSettings) { mutableStateOf(appSettings.address) }
    var phone by remember(appSettings) { mutableStateOf(appSettings.contactPhone) }
    var email by remember(appSettings) { mutableStateOf(appSettings.contactEmail) }
    var schedule by remember(appSettings) { mutableStateOf(appSettings.weeklyTestSchedule) }
    var officeHours by remember(appSettings) { mutableStateOf(appSettings.officeHours) }
    var aboutText by remember(appSettings) { mutableStateOf(appSettings.aboutText) }
    var admissionInfo by remember(appSettings) { mutableStateOf(appSettings.admissionInfo) }
    var importantNotice by remember(appSettings) { mutableStateOf(appSettings.importantNotice) }
    var locationVerified by remember(appSettings) { mutableStateOf(appSettings.locationVerified) }
    var admissionOpen by remember(appSettings) { mutableStateOf(appSettings.admissionOpen) }
    var uploadingLogo by remember { mutableStateOf(false) }
    var logoStatus by remember { mutableStateOf<String?>(null) }

    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "image/png"
            uploadingLogo = true
            logoStatus = null
            scope.launch {
                FirebaseStorageHelper.uploadFile(
                    context = context,
                    uri = uri,
                    folder = StorageFolder.APP_ASSETS,
                    mimeType = mime,
                    fileName = "institute_logo.png"
                ).onSuccess { res ->
                    logoUrl = res.downloadUrl
                    logoStatus = "Logo uploaded — tap Save to apply"
                }.onFailure { err ->
                    logoStatus = err.localizedMessage ?: "Logo upload failed"
                }
                uploadingLogo = false
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            AdminSectionCard("Institute & Branding Settings") {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (logoUrl.isNotBlank()) {
                        AsyncImage(
                            model = logoUrl,
                            contentDescription = "Institute Logo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(56.dp).clip(CircleShape)
                        )
                    }
                    OutlinedButton(
                        onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                        enabled = !uploadingLogo,
                        modifier = Modifier.weight(1f).testTag("admin_upload_logo_btn")
                    ) {
                        Icon(Icons.Filled.Image, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(if (uploadingLogo) "Uploading..." else "Upload Institute Logo")
                    }
                }
                if (uploadingLogo) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                if (!logoStatus.isNullOrBlank()) {
                    Text(
                        logoStatus.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (logoStatus!!.contains("uploaded", ignoreCase = true)) GkcTealSuccess else MaterialTheme.colorScheme.error
                    )
                }
                OutlinedTextField(value = instName, onValueChange = { instName = it }, label = { Text("Institute Name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = appName, onValueChange = { appName = it }, label = { Text("App Name") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = tagline, onValueChange = { tagline = it }, label = { Text("Tagline") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text("Institute Address") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Contact Phone") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Contact Email") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = officeHours, onValueChange = { officeHours = it }, label = { Text("Office Hours") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = schedule, onValueChange = { schedule = it }, label = { Text("Weekly Test Schedule") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = aboutText, onValueChange = { aboutText = it }, label = { Text("About Section") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = admissionInfo, onValueChange = { admissionInfo = it }, label = { Text("Admission Information") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = importantNotice, onValueChange = { importantNotice = it }, label = { Text("Important App Notice") }, minLines = 2, modifier = Modifier.fillMaxWidth())

                Text("Supported Classes & Boards", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    AssistChip(onClick = {}, label = { Text("Classes 1–12") })
                    CoachingCatalog.boardsList.forEach { b ->
                        AssistChip(onClick = {}, label = { Text(b) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Location Verified on Google Maps", modifier = Modifier.weight(1f))
                    Switch(checked = locationVerified, onCheckedChange = { locationVerified = it })
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Admissions Open", modifier = Modifier.weight(1f))
                    Switch(checked = admissionOpen, onCheckedChange = { admissionOpen = it })
                }
                Button(
                    onClick = {
                        onSaveSettings(
                            instName, tagline, address, phone, email, schedule, officeHours,
                            locationVerified, admissionOpen, appSettings.defaultLanguage,
                            appName, logoUrl, aboutText, admissionInfo, importantNotice
                        )
                    },
                    enabled = !uploadingLogo && instName.trim().length >= 2 && address.trim().length >= 5,
                    modifier = Modifier.fillMaxWidth().testTag("admin_save_settings_btn")
                ) { Text("Save App Settings") }
            }
        }
        item {
            AdminSectionCard("GKC AI TEACHER Controls (No API Keys Exposed)") {
                AdminAiConfigSection(aiConfig = aiConfig, allAiUsage = allAiUsage, onSaveAiConfig = onSaveAiConfig)
            }
        }
        item {
            HorizontalDivider()
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Developed by MR BHAVESH",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)
            )
        }
    }
}

@Composable
internal fun AdminReportsTab(
    students: List<StudentProfile>,
    teachers: List<TeacherProfile>,
    whitelist: List<TeacherWhitelist>,
    materials: List<StudyMaterial>,
    homeworkList: List<Homework>,
    homeworkSubmissions: List<HomeworkSubmission>,
    assignments: List<Assignment>,
    assignmentSubmissions: List<Submission>,
    announcements: List<Announcement>,
    notificationHistory: List<NotificationHistoryRecord>,
    activityLogs: List<AdminActivityLog>
) {
    var classFilter by remember { mutableStateOf("All") }
    var daysFilter by remember { mutableIntStateOf(0) } // 0=All, 7=7d, 30=30d
    val cutoffSeconds = remember(daysFilter) {
        if (daysFilter == 0) 0L else (System.currentTimeMillis() / 1000L) - (daysFilter * 86400L)
    }

    val filteredStudents = remember(students, classFilter, cutoffSeconds) {
        students.filter { st ->
            (classFilter == "All" || st.className.equals(classFilter, ignoreCase = true)) &&
                (cutoffSeconds == 0L || (st.createdAt?.seconds ?: 0L) >= cutoffSeconds)
        }
    }
    val filteredMaterials = remember(materials, classFilter, cutoffSeconds) {
        materials.filter { m ->
            (classFilter == "All" || m.className.equals(classFilter, ignoreCase = true)) &&
                (cutoffSeconds == 0L || (m.createdAt?.seconds ?: 0L) >= cutoffSeconds)
        }
    }
    val filteredHomework = remember(homeworkList, classFilter, cutoffSeconds) {
        homeworkList.filter { h ->
            (classFilter == "All" || h.className.equals(classFilter, ignoreCase = true)) &&
                (cutoffSeconds == 0L || (h.createdAt?.seconds ?: 0L) >= cutoffSeconds)
        }
    }
    val filteredAssignments = remember(assignments, classFilter, cutoffSeconds) {
        assignments.filter { a ->
            (classFilter == "All" || a.className.equals(classFilter, ignoreCase = true)) &&
                (cutoffSeconds == 0L || (a.createdAt?.seconds ?: 0L) >= cutoffSeconds)
        }
    }
    val filteredNotices = remember(announcements, classFilter, cutoffSeconds) {
        announcements.filter { n ->
            (classFilter == "All" || n.targetClass == "All" || n.targetClass.equals(classFilter, ignoreCase = true)) &&
                (cutoffSeconds == 0L || (n.createdAt?.seconds ?: 0L) >= cutoffSeconds)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = daysFilter == 0, onClick = { daysFilter = 0 }, label = { Text("All Time") })
                FilterChip(selected = daysFilter == 7, onClick = { daysFilter = 7 }, label = { Text("Last 7 Days") })
                FilterChip(selected = daysFilter == 30, onClick = { daysFilter = 30 }, label = { Text("Last 30 Days") })
            }
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item { FilterChip(selected = classFilter == "All", onClick = { classFilter = "All" }, label = { Text("All Classes") }) }
                items(CoachingCatalog.classesList) { c ->
                    FilterChip(selected = classFilter == c, onClick = { classFilter = c }, label = { Text(c.removePrefix("Class ")) })
                }
            }
        }
        item {
            AdminSectionCard("Summary Reports ($classFilter)") {
                Text("Student Registrations: ${filteredStudents.size}", style = MaterialTheme.typography.bodyMedium)
                Text(
                    "Active / Inactive Students: ${filteredStudents.count { it.active }} active • ${filteredStudents.count { !it.active }} inactive",
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    "Teachers: ${teachers.count { it.active }} active • ${whitelist.size} / 5 configured slots",
                    style = MaterialTheme.typography.bodySmall
                )
                Text("Study Material Uploads: ${filteredMaterials.size} (${filteredMaterials.count { it.materialType == "PDF" }} PDF, ${filteredMaterials.count { it.materialType == "VIDEO" }} Video)", style = MaterialTheme.typography.bodySmall)
                Text("Homework & Assignments: ${filteredHomework.size} HW (${homeworkSubmissions.size} subs) • ${filteredAssignments.size} Asg (${assignmentSubmissions.size} subs)", style = MaterialTheme.typography.bodySmall)
                Text("Notices Published: ${filteredNotices.count { it.published }} / ${filteredNotices.size} total • Notification History: ${notificationHistory.size}", style = MaterialTheme.typography.bodySmall)
            }
        }
        item {
            AdminSectionCard("Teacher Activity Breakdown") {
                if (teachers.isEmpty()) {
                    Text("No active teacher profiles yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    teachers.forEach { t ->
                        val mCount = materials.count { it.teacherId == t.userId }
                        val hCount = homeworkList.count { it.teacherId == t.userId }
                        val aCount = assignments.count { it.teacherId == t.userId }
                        Text(
                            "• ${t.fullName} (${t.slotId}): $mCount materials, $hCount HW, $aCount assignments",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
        item {
            Text("Admin Activity Log (Immutable Audit Trail)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = GkcNavy)
        }
        if (activityLogs.isEmpty()) {
            item { EmptyStateCard(title = "No admin actions logged yet", subtitle = "Role changes, account activations, deletions, and settings updates appear here automatically.") }
        } else {
            items(activityLogs, key = { it.id }) { log ->
                Card(
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(log.actionType.replace("_", " "), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                        Text(log.summary, style = MaterialTheme.typography.bodySmall)
                        Text(
                            "By ${log.actorName} • ${log.targetType} • ${formatAdminDate(log.createdAt?.seconds)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
