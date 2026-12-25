package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.FirebaseStorageHelper
import com.example.data.StorageFolder
import com.example.data.TeacherProfile
import com.example.data.UserAccount
import com.example.data.UserRole
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.GkcGold
import com.example.ui.theme.GkcNavy
import com.example.ui.theme.GkcTealSuccess
import com.example.viewmodel.UiState
import kotlinx.coroutines.launch

@Composable
fun TeachersScreen(
    strings: AppStrings,
    account: UserAccount,
    teachersState: UiState<List<TeacherProfile>>,
    onUpdateTeacher: (
        teacherUid: String,
        fullName: String,
        qualification: String,
        subject: String,
        designation: String,
        mobileNumber: String,
        email: String,
        bio: String,
        photoUrl: String?
    ) -> Unit,
    onToggleTeacherPublished: (teacherUid: String, published: Boolean) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val role = UserRole.fromRaw(account.role)
    val isAdmin = role == UserRole.ADMIN
    val allTeachers = (teachersState as? UiState.Success)?.data.orEmpty()
    val teachers = remember(allTeachers, isAdmin, role) {
        if (role == UserRole.STUDENT) allTeachers.filter { it.published && it.active } else allTeachers
    }
    var editingTeacher by remember { mutableStateOf<TeacherProfile?>(null) }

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
                Text(strings.teachersDirectory, style = MaterialTheme.typography.headlineSmall)
                Text(
                    "Gyan Kunj Classes • Authorized Faculty (Max 5 Slots)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (teachers.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                EmptyStateCard(
                    title = "No faculty profiles active yet",
                    subtitle = "Once the Administrator authorizes the 5 teacher accounts and teachers verify their slots, their profiles appear here."
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(teachers, key = { it.userId }) { teacher ->
                    val canEdit = role == UserRole.ADMIN ||
                        (role == UserRole.TEACHER && teacher.userId == account.userId)
                    TeacherCard(
                        teacher = teacher,
                        canEdit = canEdit,
                        isAdmin = isAdmin,
                        onEdit = { editingTeacher = teacher },
                        onTogglePublished = { onToggleTeacherPublished(teacher.userId, !teacher.published) },
                        onCall = {
                            if (teacher.mobileNumber.isNotBlank()) {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_DIAL, Uri.parse("tel:${teacher.mobileNumber}"))
                                    )
                                }
                            }
                        },
                        onEmail = {
                            if (teacher.email.isNotBlank()) {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${teacher.email}"))
                                    )
                                }
                            }
                        }
                    )
                }
            }
        }
    }

    editingTeacher?.let { target ->
        EditTeacherDialog(
            teacher = target,
            onDismiss = { editingTeacher = null },
            onSave = { name, qual, subj, desig, phone, email, bio, photo ->
                onUpdateTeacher(target.userId, name, qual, subj, desig, phone, email, bio, photo)
                editingTeacher = null
            }
        )
    }
}

@Composable
private fun TeacherCard(
    teacher: TeacherProfile,
    canEdit: Boolean,
    isAdmin: Boolean,
    onEdit: () -> Unit,
    onTogglePublished: () -> Unit,
    onCall: () -> Unit,
    onEmail: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (teacher.photoUrl.isNotBlank()) {
                    AsyncImage(
                        model = teacher.photoUrl,
                        contentDescription = teacher.fullName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Surface(
                        shape = CircleShape,
                        color = GkcNavy,
                        border = BorderStroke(2.dp, GkcGold),
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            val initials = teacher.fullName
                                .split(" ")
                                .filter { it.isNotBlank() }
                                .take(2)
                                .joinToString("") { it.first().uppercase() }
                                .ifBlank { "GK" }
                            Text(
                                text = initials,
                                style = MaterialTheme.typography.titleLarge,
                                color = GkcGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(teacher.fullName, style = MaterialTheme.typography.titleLarge)
                    Text(
                        "${teacher.designation} • ${teacher.subject}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        teacher.qualification,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (!teacher.published) {
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                "Hidden from students",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                if (isAdmin) {
                    IconButton(
                        onClick = onTogglePublished,
                        modifier = Modifier.testTag("toggle_teacher_publish_${teacher.userId}")
                    ) {
                        Icon(
                            imageVector = if (teacher.published) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                            contentDescription = if (teacher.published) "Hide teacher from students" else "Publish teacher to directory",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                if (canEdit) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("edit_teacher_${teacher.userId}")
                    ) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit teacher profile")
                    }
                }
            }

            if (teacher.bio.isNotBlank()) {
                Spacer(Modifier.height(10.dp))
                Text(
                    teacher.bio,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (teacher.mobileNumber.isNotBlank()) {
                    FilledTonalButton(
                        onClick = onCall,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Phone, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(teacher.mobileNumber, maxLines = 1)
                    }
                }
                if (teacher.email.isNotBlank()) {
                    OutlinedButton(
                        onClick = onEmail,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Email", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun EditTeacherDialog(
    teacher: TeacherProfile,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String, String, String, String?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var fullName by remember { mutableStateOf(teacher.fullName) }
    var qualification by remember { mutableStateOf(teacher.qualification) }
    var subject by remember { mutableStateOf(teacher.subject) }
    var designation by remember { mutableStateOf(teacher.designation) }
    var mobileNumber by remember { mutableStateOf(teacher.mobileNumber) }
    var email by remember { mutableStateOf(teacher.email) }
    var bio by remember { mutableStateOf(teacher.bio) }
    var photoUrl by remember { mutableStateOf(teacher.photoUrl) }
    var uploadingPhoto by remember { mutableStateOf(false) }
    var photoUploadMsg by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            val resolvedName = queryFileName(context, uri) ?: "teacher_photo.jpg"
            val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
            uploadingPhoto = true
            photoUploadMsg = null
            scope.launch {
                FirebaseStorageHelper.uploadFile(
                    context = context,
                    uri = uri,
                    folder = StorageFolder.TEACHER_PROFILES,
                    mimeType = mime,
                    fileName = resolvedName
                ).onSuccess { res ->
                    photoUrl = res.downloadUrl
                    photoUploadMsg = "Photo uploaded to GKC Cloud"
                }.onFailure { err ->
                    photoUploadMsg = err.localizedMessage ?: "Photo upload failed"
                }
                uploadingPhoto = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Teacher Profile") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = fullName, onValueChange = { fullName = it }, label = { Text("Full Name") })
                OutlinedTextField(value = qualification, onValueChange = { qualification = it }, label = { Text("Qualification") })
                OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") })
                OutlinedTextField(value = designation, onValueChange = { designation = it }, label = { Text("Designation") })
                OutlinedTextField(value = mobileNumber, onValueChange = { mobileNumber = it }, label = { Text("Contact Phone") })
                OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Contact Email") })
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    enabled = !uploadingPhoto,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.Image, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(if (uploadingPhoto) "Uploading Photo..." else "Upload Profile Photo")
                }
                if (uploadingPhoto) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                if (!photoUploadMsg.isNullOrBlank()) {
                    Text(
                        photoUploadMsg.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (photoUploadMsg!!.contains("uploaded", ignoreCase = true)) GkcTealSuccess else MaterialTheme.colorScheme.error
                    )
                }
                OutlinedTextField(value = photoUrl, onValueChange = { photoUrl = it }, label = { Text("Photo URL (Optional)") })
                OutlinedTextField(value = bio, onValueChange = { bio = it }, label = { Text("Bio") }, minLines = 2)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        fullName, qualification, subject, designation, mobileNumber, email, bio,
                        photoUrl.trim().takeIf { it.isNotBlank() }
                    )
                },
                enabled = !uploadingPhoto && fullName.trim().length >= 2
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
