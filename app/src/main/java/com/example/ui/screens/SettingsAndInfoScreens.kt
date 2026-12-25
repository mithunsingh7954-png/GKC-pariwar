package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContactPhone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AppSetting
import com.example.data.CoachingCatalog
import com.example.data.UserAccount
import com.example.data.UserRole
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.GkcGold
import com.example.ui.theme.GkcGoldContainer
import com.example.ui.theme.GkcNavy
import com.example.ui.theme.GkcRoyalBlue
import com.example.ui.theme.GkcTealSuccess

@Composable
fun SettingsScreen(
    strings: AppStrings,
    account: UserAccount,
    isAdminIdentity: Boolean,
    appSettings: AppSetting,
    language: String,
    notificationsEnabled: Boolean,
    isOnline: Boolean,
    onLanguageChange: (String) -> Unit,
    onNotificationsToggle: (Boolean) -> Unit,
    onUpdateStudentProfile: (String, String, String, String, String) -> Unit,
    onSwitchAdminRole: (String) -> Unit,
    onOpenCoachingFeatures: () -> Unit,
    onOpenCoachingLocation: () -> Unit,
    onOpenNoticeBoard: () -> Unit = {},
    onOpenNotifications: () -> Unit = {},
    onOpenContactUs: () -> Unit = {},
    onOpenAiAssistant: () -> Unit,
    onOpenTeachersDirectory: () -> Unit,
    onOpenAdminConsole: () -> Unit,
    onLogout: () -> Unit
) {
    val role = UserRole.fromRaw(account.role)
    var showEditProfile by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(strings.profileManagement, style = MaterialTheme.typography.headlineSmall)
        }

        // Profile Card
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        border = BorderStroke(1.5.dp, GkcGold),
                        modifier = Modifier.size(54.dp)
                    ) {
                        if (account.photoUrl.isNotBlank()) {
                            AsyncImage(
                                model = account.photoUrl,
                                contentDescription = account.fullName.ifBlank { "Profile photo" },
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.profileManagement, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))
                        Text(account.fullName.ifBlank { "GKC Member" }, style = MaterialTheme.typography.titleLarge)
                        Text(account.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        if (role == UserRole.STUDENT) {
                            Text(
                                listOf(
                                    account.className,
                                    account.board,
                                    "Sec ${account.section}",
                                    account.mobileNumber
                                ).filter { it.isNotBlank() }.joinToString(" • "),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Text(
                                "Role: ${account.role.uppercase()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
                    }
                    if (role == UserRole.STUDENT) {
                        IconButton(
                            onClick = { showEditProfile = true },
                            modifier = Modifier.testTag("settings_edit_profile")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit profile")
                        }
                    }
                }
            }
        }

        // Connection Status
        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isOnline) Icons.Filled.Wifi else Icons.Filled.WifiOff,
                        contentDescription = null,
                        tint = if (isOnline) GkcTealSuccess else MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Connection Status", style = MaterialTheme.typography.titleSmall)
                        Text(
                            if (isOnline) strings.onlineLabel else strings.offlineLabel,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (isOnline) GkcTealSuccess else MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }

        // Language Switcher (Hindi / English)
        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.width(10.dp))
                        Text(strings.languageLabel, style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = language == "en",
                            onClick = { onLanguageChange("en") },
                            label = { Text("English") },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_lang_en")
                        )
                        FilterChip(
                            selected = language == "hi",
                            onClick = { onLanguageChange("hi") },
                            label = { Text("हिंदी (Hindi)") },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_lang_hi")
                        )
                    }
                }
            }
        }

        // Notifications Toggle
        item {
            Card(
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.NotificationsActive, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.notifications, style = MaterialTheme.typography.titleSmall)
                        Text("Alerts for exams, notices & homework", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(
                        checked = notificationsEnabled,
                        onCheckedChange = onNotificationsToggle
                    )
                }
            }
        }

        // Institute Info Pages: Coaching Features & Coaching Location
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onOpenAiAssistant,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("settings_ai_btn")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(6.dp))
                    Text("GKC AI", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenTeachersDirectory,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("settings_teachers_btn")
                ) {
                    Icon(Icons.Filled.Groups, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Faculty", maxLines = 1)
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onOpenCoachingFeatures,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("settings_features_btn")
                ) {
                    Icon(Icons.Filled.Star, contentDescription = null, tint = GkcGold)
                    Spacer(Modifier.width(6.dp))
                    Text("About Us", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenCoachingLocation,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("settings_location_btn")
                ) {
                    Icon(Icons.Filled.LocationOn, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Location", maxLines = 1)
                }
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(
                    onClick = onOpenNoticeBoard,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("settings_notices_btn")
                ) {
                    Icon(Icons.Filled.Campaign, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Notices", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onOpenNotifications,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("settings_notifications_center_btn")
                ) {
                    Icon(Icons.Filled.NotificationsActive, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text("Alerts", maxLines = 1)
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onOpenContactUs,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("settings_contact_btn")
            ) {
                Icon(Icons.Filled.ContactPhone, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Contact Us & Admission Enquiry")
            }
        }

        if (role == UserRole.ADMIN) {
            item {
                Button(
                    onClick = onOpenAdminConsole,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("settings_admin_console_btn"),
                    colors = ButtonDefaults.buttonColors(containerColor = GkcNavy)
                ) {
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = GkcGold)
                    Spacer(Modifier.width(8.dp))
                    Text(strings.adminConsole)
                }
            }
        }

        if (isAdminIdentity) {
            item {
                OutlinedButton(
                    onClick = {
                        onSwitchAdminRole(if (role == UserRole.ADMIN) "teacher" else "admin")
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("settings_switch_admin_teacher_role")
                ) {
                    Text(
                        if (role == UserRole.ADMIN) "Switch to Separate Teacher 1 Role"
                        else "Switch Back to Administrator Role"
                    )
                }
            }
        }

        // Secure Logout
        item {
            OutlinedButton(
                onClick = onLogout,
                colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("settings_logout_btn")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = strings.logout)
                Spacer(Modifier.width(8.dp))
                Text(strings.logout)
            }
        }

        // Mandatory Exact Footer
        item {
            Spacer(Modifier.height(8.dp))
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = GkcGoldContainer.copy(alpha = 0.7f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "${appSettings.instituteName} • ${appSettings.tagline}",
                        style = MaterialTheme.typography.labelMedium,
                        color = GkcNavy,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = strings.developedByFooter,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = GkcNavy,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("developed_by_footer")
                    )
                }
            }
        }
    }

    if (showEditProfile) {
        EditStudentProfileDialog(
            account = account,
            onDismiss = { showEditProfile = false },
            onSave = { name, phone, cls, board, sec ->
                onUpdateStudentProfile(name, phone, cls, board, sec)
                showEditProfile = false
            }
        )
    }
}

@Composable
private fun EditStudentProfileDialog(
    account: UserAccount,
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, String) -> Unit
) {
    var name by remember { mutableStateOf(account.fullName) }
    var phone by remember { mutableStateOf(account.mobileNumber) }
    var cls by remember { mutableStateOf(account.className.ifBlank { "Class 10" }) }
    var board by remember { mutableStateOf(account.board.ifBlank { "CBSE" }) }
    var sec by remember { mutableStateOf(account.section.ifBlank { "A" }) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Update Student Profile") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Full Name") })
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Mobile Number (Optional)") }
                )
                Text("Class (1–12)", style = MaterialTheme.typography.labelSmall)
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(CoachingCatalog.classesList) { c ->
                        FilterChip(selected = cls == c, onClick = { cls = c }, label = { Text(c.removePrefix("Class ")) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CoachingCatalog.boardsList.forEach { b ->
                        FilterChip(selected = board == b, onClick = { board = b }, label = { Text(b) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CoachingCatalog.sectionsList.forEach { s ->
                        FilterChip(selected = sec == s, onClick = { sec = s }, label = { Text("Sec $s") })
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, phone, cls, board, sec) },
                enabled = name.trim().length >= 2
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoachingFeaturesScreen(
    strings: AppStrings,
    onOpenLocation: () -> Unit = {},
    onOpenTeachers: () -> Unit = {},
    onOpenContact: () -> Unit = {},
    onBack: () -> Unit
) {
    BackHandler { onBack() }

    val features = listOf(
        "Basic to Advanced Learning" to "Step-by-step concept clarity from fundamentals to mastery.",
        "Weekly Tests" to "Regular Sunday assessments with evaluation and scorecards.",
        "Experienced Teachers" to "Dedicated subject specialists mentoring every batch.",
        "Personal Attention" to "Focused class sizes so every student's progress is followed.",
        "Doubt Classes" to "Dedicated doubt-clearing sessions plus GKC AI TEACHER support.",
        "Study Materials" to "Curated PDF notes, formula sheets, practice sets, and video lessons.",
        "Competitive Exam Preparation" to "Strong foundation for Navodaya, Olympiad, NTSE & Board toppers.",
        "Parent Communication" to "Regular updates on attendance, homework, and exam scores.",
        "Student Progress Reports" to "Comprehensive reports tracking growth across every subject."
    )

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("About ${CoachingCatalog.INSTITUTE_NAME}") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("features_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = GkcNavy),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(CoachingCatalog.INSTITUTE_NAME, style = MaterialTheme.typography.headlineSmall, color = GkcGold)
                        Text(CoachingCatalog.TAGLINE, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Surface(shape = RoundedCornerShape(8.dp), color = GkcGold) {
                                Text(
                                    "Classes 1–12",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GkcNavy,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                            Surface(shape = RoundedCornerShape(8.dp), color = Color.White.copy(alpha = 0.2f)) {
                                Text(
                                    "CBSE & BSEB",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            CoachingCatalog.ADDRESS,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f)
                        )
                    }
                }
            }
            items(features) { (title, desc) ->
                Card(
                    shape = MaterialTheme.shapes.medium,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = GkcTealSuccess,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(title, style = MaterialTheme.typography.titleMedium)
                            Spacer(Modifier.height(2.dp))
                            Text(
                                desc,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
            item {
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(onClick = onOpenTeachers, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("Faculty", maxLines = 1)
                    }
                    OutlinedButton(onClick = onOpenLocation, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("Location", maxLines = 1)
                    }
                    Button(onClick = onOpenContact, modifier = Modifier.weight(1f).height(48.dp)) {
                        Text("Enquire", maxLines = 1)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoachingLocationScreen(
    strings: AppStrings,
    appSettings: AppSetting,
    isAdmin: Boolean = false,
    onSaveLocationSettings: (address: String, phone: String, officeHours: String, verified: Boolean) -> Unit = { _, _, _, _ -> },
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    var showEditLocation by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(strings.coachingLocation) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("location_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (isAdmin) {
                        IconButton(
                            onClick = { showEditLocation = true },
                            modifier = Modifier.testTag("edit_location_admin_btn")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit and verify location")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.gkc_campus_banner_1797243401799),
                contentDescription = appSettings.instituteName,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .clip(MaterialTheme.shapes.large)
            )

            // Fixed Institute Location Card (uses pure Google Maps address/directions URLs — no invented coordinates)
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(148.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFFE8F0FA))
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val gridColor = Color(0xFFD0DFF2)
                            for (x in 1..6) {
                                drawLine(
                                    color = gridColor,
                                    start = Offset(size.width * x / 7f, 0f),
                                    end = Offset(size.width * x / 7f, size.height),
                                    strokeWidth = 2f
                                )
                            }
                            for (y in 1..4) {
                                drawLine(
                                    color = gridColor,
                                    start = Offset(0f, size.height * y / 5f),
                                    end = Offset(size.width, size.height * y / 5f),
                                    strokeWidth = 2f
                                )
                            }
                            drawLine(
                                color = GkcRoyalBlue.copy(alpha = 0.45f),
                                start = Offset(0f, size.height * 0.65f),
                                end = Offset(size.width, size.height * 0.38f),
                                strokeWidth = 10f,
                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(20f, 10f))
                            )
                            drawCircle(
                                color = GkcGold.copy(alpha = 0.35f),
                                radius = 44f,
                                center = Offset(size.width * 0.5f, size.height * 0.48f)
                            )
                        }
                        Column(
                            modifier = Modifier.align(Alignment.Center),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = "Gyan Kunj Classes Pin",
                                tint = GkcNavy,
                                modifier = Modifier.size(40.dp)
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = GkcNavy
                            ) {
                                Text(
                                    text = "${appSettings.instituteName} • Fixed Campus",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = GkcGold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(appSettings.instituteName, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (appSettings.locationVerified) GkcTealSuccess else GkcGoldContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (appSettings.locationVerified) {
                                    Icon(Icons.Filled.Verified, contentDescription = null, tint = Color.White, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(4.dp))
                                }
                                Text(
                                    if (appSettings.locationVerified) "Verified" else "Unverified Pin",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (appSettings.locationVerified) Color.White else GkcNavy
                                )
                            }
                        }
                    }
                    Text(
                        appSettings.address,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "Office Hours: ${appSettings.officeHours} • Fixed institute location only (no live tracking).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )

                    Button(
                        onClick = {
                            CoachingLocationHelper.openMapsSearch(context, appSettings.instituteName, appSettings.address)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("open_google_maps_btn")
                    ) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Open in Google Maps")
                    }

                    OutlinedButton(
                        onClick = {
                            CoachingLocationHelper.openMapsDirections(context, appSettings.instituteName, appSettings.address)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("get_directions_btn")
                    ) {
                        Icon(Icons.Filled.Directions, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.openDirections)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                CoachingLocationHelper.copyAddress(context, appSettings.instituteName, appSettings.address)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("copy_address_btn")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Copy Address", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                CoachingLocationHelper.shareLocation(context, appSettings.instituteName, appSettings.address)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("share_location_btn")
                        ) {
                            Icon(Icons.Filled.Share, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Share", maxLines = 1)
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_DIAL, Uri.parse("tel:${appSettings.contactPhone}"))
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("call_coaching_btn")
                    ) {
                        Icon(Icons.Filled.Phone, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("${strings.contactCoaching} (${appSettings.contactPhone})")
                    }
                }
            }
        }
    }

    if (showEditLocation) {
        var address by remember(appSettings.address) { mutableStateOf(appSettings.address) }
        var phone by remember(appSettings.contactPhone) { mutableStateOf(appSettings.contactPhone) }
        var hours by remember(appSettings.officeHours) { mutableStateOf(appSettings.officeHours) }
        var verified by remember(appSettings.locationVerified) { mutableStateOf(appSettings.locationVerified) }

        AlertDialog(
            onDismissRequest = { showEditLocation = false },
            title = { Text("Edit & Verify Campus Location") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = { Text("Official Address") },
                        minLines = 2
                    )
                    OutlinedTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = { Text("Coaching Phone") }
                    )
                    OutlinedTextField(
                        value = hours,
                        onValueChange = { hours = it },
                        label = { Text("Office Hours") }
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Mark address as Admin Verified", modifier = Modifier.weight(1f))
                        Switch(checked = verified, onCheckedChange = { verified = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveLocationSettings(address, phone, hours, verified)
                        showEditLocation = false
                    },
                    enabled = address.trim().length >= 5 && phone.trim().length >= 6
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showEditLocation = false }) { Text("Cancel") }
            }
        )
    }
}
