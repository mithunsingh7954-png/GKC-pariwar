package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AdmissionEnquiry
import com.example.data.Announcement
import com.example.data.AppSetting
import com.example.data.CoachingCatalog
import com.example.data.GkcNotificationHelper
import com.example.data.NotificationHistoryRecord
import com.example.data.NotificationItem
import com.example.data.UserAccount
import com.example.data.UserRole
import com.example.ui.theme.GkcGold
import com.example.ui.theme.GkcGoldContainer
import com.example.ui.theme.GkcNavy
import com.example.ui.theme.GkcTealSuccess
import com.example.viewmodel.UiState
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Builds pure Google Maps URLs using the institute name and verified address text only.
 * Never invents hardcoded latitude/longitude coordinates.
 */
object CoachingLocationHelper {
    fun buildQueryText(instituteName: String, address: String): String {
        val cleanName = instituteName.trim().ifBlank { CoachingCatalog.INSTITUTE_NAME }
        val cleanAddress = address.trim().ifBlank { CoachingCatalog.ADDRESS }
        return "$cleanName, $cleanAddress"
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value, StandardCharsets.UTF_8.name())

    fun buildGeoIntentUri(instituteName: String, address: String): String =
        "geo:0,0?q=${encode(buildQueryText(instituteName, address))}"

    fun buildMapsSearchUrl(instituteName: String, address: String): String =
        "https://www.google.com/maps/search/?api=1&query=${encode(buildQueryText(instituteName, address))}"

    fun buildMapsDirectionsUrl(instituteName: String, address: String): String =
        "https://www.google.com/maps/dir/?api=1&destination=${encode(buildQueryText(instituteName, address))}"

    fun openMapsSearch(context: Context, instituteName: String, address: String) {
        val geoUri = Uri.parse(buildGeoIntentUri(instituteName, address))
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, geoUri)) }.onFailure {
            val webUri = Uri.parse(buildMapsSearchUrl(instituteName, address))
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, webUri)) }
        }
    }

    fun openMapsDirections(context: Context, instituteName: String, address: String) {
        val webUri = Uri.parse(buildMapsDirectionsUrl(instituteName, address))
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, webUri)) }.onFailure {
            openMapsSearch(context, instituteName, address)
        }
    }

    fun copyAddress(context: Context, instituteName: String, address: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        val text = buildQueryText(instituteName, address)
        clipboard?.setPrimaryClip(ClipData.newPlainText("Institute Address", text))
        Toast.makeText(context, "Address copied to clipboard", Toast.LENGTH_SHORT).show()
    }

    fun shareLocation(context: Context, instituteName: String, address: String) {
        val mapsUrl = buildMapsSearchUrl(instituteName, address)
        val shareText = "${buildQueryText(instituteName, address)}\nGoogle Maps: $mapsUrl"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, instituteName.ifBlank { CoachingCatalog.INSTITUTE_NAME })
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        runCatching {
            context.startActivity(Intent.createChooser(intent, "Share Coaching Location"))
        }
    }
}

private fun formatNoticeCategory(category: String): String {
    return when (category.uppercase()) {
        "GENERAL" -> "General"
        "EXAM_NOTICE" -> "Exam Notice"
        "HOMEWORK_NOTICE" -> "Homework"
        "HOLIDAY" -> "Holiday"
        "ADMISSION" -> "Admission"
        "IMPORTANT" -> "Important"
        "CLASS_NOTICE" -> "Class Notice"
        else -> category.replace("_", " ").lowercase().replaceFirstChar { it.uppercase() }
    }
}

private fun formatTimestampSeconds(seconds: Long?): String {
    if (seconds == null || seconds <= 0L) return ""
    return runCatching {
        SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(Date(seconds * 1000L))
    }.getOrDefault("")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NoticeBoardScreen(
    account: UserAccount,
    announcementsState: UiState<List<Announcement>>,
    onOpenCreateNotice: () -> Unit,
    onTogglePublished: (String, Boolean) -> Unit,
    onDeleteNotice: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val role = UserRole.fromRaw(account.role)
    val isTeacherOrAdmin = role == UserRole.TEACHER || role == UserRole.ADMIN
    var selectedCategory by remember { mutableStateOf("ALL") }

    val rawNotices = (announcementsState as? UiState.Success)?.data.orEmpty()
    val visibleNotices = remember(rawNotices, selectedCategory, isTeacherOrAdmin) {
        rawNotices.filter { notice ->
            val publishOk = isTeacherOrAdmin || notice.published
            val catOk = selectedCategory == "ALL" || notice.category.equals(selectedCategory, ignoreCase = true)
            publishOk && catOk
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Notice Board") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("notices_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        },
        floatingActionButton = {
            if (isTeacherOrAdmin) {
                FloatingActionButton(
                    onClick = onOpenCreateNotice,
                    containerColor = GkcNavy,
                    contentColor = GkcGold,
                    modifier = Modifier.testTag("notices_create_fab")
                ) {
                    Icon(Icons.Filled.Campaign, contentDescription = "Post Notice")
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedCategory == "ALL",
                        onClick = { selectedCategory = "ALL" },
                        label = { Text("All") },
                        modifier = Modifier.testTag("notice_filter_all")
                    )
                }
                items(CoachingCatalog.announcementCategories) { (code, label) ->
                    FilterChip(
                        selected = selectedCategory == code,
                        onClick = { selectedCategory = code },
                        label = { Text(label.removeSuffix(" Notice").removeSuffix(" Announcement")) },
                        modifier = Modifier.testTag("notice_filter_${code.lowercase()}")
                    )
                }
            }

            if (visibleNotices.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateCard(
                        title = "No notices in this category",
                        subtitle = if (isTeacherOrAdmin) "Tap the Notice button to post an update for students."
                        else "Official notices from Gyan Kunj Classes appear here."
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(visibleNotices, key = { it.id }) { notice ->
                        val canManage = role == UserRole.ADMIN ||
                            (role == UserRole.TEACHER && notice.authorId == account.userId)
                        Card(
                            shape = MaterialTheme.shapes.large,
                            colors = CardDefaults.cardColors(
                                containerColor = when {
                                    !notice.published -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                                    notice.priority == "URGENT" -> GkcGoldContainer
                                    else -> MaterialTheme.colorScheme.surface
                                }
                            ),
                            border = BorderStroke(
                                1.dp,
                                if (notice.priority == "URGENT" && notice.published) GkcGold else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = GkcNavy
                                        ) {
                                            Text(
                                                text = formatNoticeCategory(notice.category),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = GkcGold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                        if (notice.priority == "URGENT") {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.error
                                            ) {
                                                Text(
                                                    text = "URGENT",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        if (isTeacherOrAdmin && !notice.published) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.outline
                                            ) {
                                                Text(
                                                    text = "DRAFT",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }

                                    if (canManage) {
                                        Row {
                                            IconButton(
                                                onClick = { onTogglePublished(notice.id, !notice.published) },
                                                modifier = Modifier.testTag("toggle_notice_${notice.id}")
                                            ) {
                                                Icon(
                                                    imageVector = if (notice.published) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                                    contentDescription = if (notice.published) "Unpublish notice" else "Publish notice",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            IconButton(
                                                onClick = { onDeleteNotice(notice.id) },
                                                modifier = Modifier.testTag("delete_notice_${notice.id}")
                                            ) {
                                                Icon(
                                                    Icons.Filled.Delete,
                                                    contentDescription = "Delete notice",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }

                                Text(notice.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(
                                    notice.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )

                                if (notice.attachmentUrl.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(notice.attachmentUrl)))
                                            }.onFailure {
                                                Toast.makeText(context, "Could not open attachment", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        modifier = Modifier.testTag("open_notice_attachment_${notice.id}")
                                    ) {
                                        Icon(Icons.Filled.AttachFile, contentDescription = null)
                                        Spacer(Modifier.width(6.dp))
                                        Text(
                                            notice.attachmentName.ifBlank { "Open Attachment" },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                val dateLabel = notice.noticeDate.ifBlank { formatTimestampSeconds(notice.createdAt?.seconds) }
                                Text(
                                    text = listOf(
                                        "${notice.targetClass} (${notice.targetBoard})",
                                        dateLabel,
                                        "By ${notice.authorName}"
                                    ).filter { it.isNotBlank() }.joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                    item { Spacer(Modifier.height(72.dp)) }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationCenterScreen(
    account: UserAccount,
    notificationsState: UiState<List<NotificationItem>>,
    historyState: UiState<List<NotificationHistoryRecord>>,
    onMarkRead: (String) -> Unit,
    onMarkAllRead: (List<String>) -> Unit,
    onSendNotification: (
        title: String,
        message: String,
        category: String,
        targetAudience: String,
        targetClass: String,
        targetBoard: String,
        targetRoute: String,
        senderName: String,
        senderRole: String
    ) -> Unit,
    onNavigateRoute: (String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val role = UserRole.fromRaw(account.role)
    val isTeacherOrAdmin = role == UserRole.TEACHER || role == UserRole.ADMIN
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    val history = (historyState as? UiState.Success)?.data.orEmpty()
    val unreadIds = remember(notifications) { notifications.filter { !it.read }.map { it.id } }

    var selectedTab by remember { mutableIntStateOf(0) }
    var unreadOnly by remember { mutableStateOf(false) }

    // Composer state (Teachers/Admins)
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("GENERAL") }
    var audience by remember { mutableStateOf(if (role == UserRole.ADMIN) "ALL_STUDENTS" else "CLASS") }
    var targetClass by remember { mutableStateOf("Class 10") }
    var targetBoard by remember { mutableStateOf("ALL") }

    val displayedNotifications = remember(notifications, unreadOnly) {
        if (unreadOnly) notifications.filter { !it.read } else notifications
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Notifications") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("notifications_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (selectedTab == 0 && unreadIds.isNotEmpty()) {
                        IconButton(
                            onClick = { onMarkAllRead(unreadIds) },
                            modifier = Modifier.testTag("mark_all_read_btn")
                        ) {
                            Icon(Icons.Filled.DoneAll, contentDescription = "Mark all as read")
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
        ) {
            if (isTeacherOrAdmin) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        label = { Text("Inbox (${unreadIds.size})") },
                        modifier = Modifier.testTag("notif_tab_inbox")
                    )
                    FilterChip(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        label = { Text("Send Alert") },
                        modifier = Modifier.testTag("notif_tab_send")
                    )
                    FilterChip(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        label = { Text("History") },
                        modifier = Modifier.testTag("notif_tab_history")
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        FilterChip(
                            selected = !unreadOnly,
                            onClick = { unreadOnly = false },
                            label = { Text("All (${notifications.size})") }
                        )
                        FilterChip(
                            selected = unreadOnly,
                            onClick = { unreadOnly = true },
                            label = { Text("Unread (${unreadIds.size})") }
                        )
                    }

                    if (displayedNotifications.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyStateCard(
                                title = if (unreadOnly) "You're all caught up!" else "No notifications yet",
                                subtitle = "Updates for study materials, homework, tests, results, and notices appear here."
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(displayedNotifications, key = { it.id }) { item ->
                                Card(
                                    onClick = {
                                        if (!item.read) onMarkRead(item.id)
                                        val route = item.targetRoute.ifBlank { GkcNotificationHelper.routeForCategory(item.category) }
                                        if (route != "notifications") onNavigateRoute(route)
                                    },
                                    shape = MaterialTheme.shapes.medium,
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (item.read) MaterialTheme.colorScheme.surface
                                        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                    ),
                                    border = BorderStroke(
                                        1.dp,
                                        if (item.read) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("notif_item_${item.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.Top
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .padding(top = 5.dp)
                                                .size(10.dp)
                                                .background(
                                                    if (item.read) Color.Transparent else GkcGold,
                                                    CircleShape
                                                )
                                        )
                                        Spacer(Modifier.width(10.dp))
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text(
                                                item.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = if (item.read) FontWeight.Normal else FontWeight.Bold
                                            )
                                            Text(
                                                item.body,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                listOf(
                                                    formatNoticeCategory(item.category),
                                                    formatTimestampSeconds(item.createdAt?.seconds)
                                                ).filter { it.isNotBlank() }.joinToString(" • "),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Icon(
                                            Icons.Filled.Notifications,
                                            contentDescription = null,
                                            tint = if (item.read) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = GkcGoldContainer.copy(alpha = 0.7f)),
                                border = BorderStroke(1.dp, GkcGold),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.Top) {
                                    Icon(Icons.Filled.Info, contentDescription = null, tint = GkcNavy)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        "Spark Plan Delivery: Notifications are delivered in real time inside Firestore and shown as local alerts when the app is active. Background FCM push when the app is closed requires a trusted server sender (Cloud Functions on Blaze plan or Admin SDK). No FCM server key is stored inside the app.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = GkcNavy
                                    )
                                }
                            }
                        }
                        item {
                            Text("Target Audience", style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (role == UserRole.ADMIN) {
                                    item {
                                        FilterChip(
                                            selected = audience == "ALL_STUDENTS",
                                            onClick = { audience = "ALL_STUDENTS" },
                                            label = { Text("All Students") }
                                        )
                                    }
                                }
                                item {
                                    FilterChip(
                                        selected = audience == "CLASS",
                                        onClick = { audience = "CLASS" },
                                        label = { Text("Selected Class") }
                                    )
                                }
                                if (role == UserRole.ADMIN) {
                                    item {
                                        FilterChip(
                                            selected = audience == "TEACHERS_ADMINS",
                                            onClick = { audience = "TEACHERS_ADMINS" },
                                            label = { Text("Teachers") }
                                        )
                                    }
                                }
                            }
                        }
                        if (audience == "CLASS") {
                            item {
                                Text("Select Class", style = MaterialTheme.typography.labelSmall)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(CoachingCatalog.classesList) { c ->
                                        FilterChip(
                                            selected = targetClass == c,
                                            onClick = { targetClass = c },
                                            label = { Text(c.removePrefix("Class ")) }
                                        )
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text("Select Board", style = MaterialTheme.typography.labelSmall)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("ALL", "CBSE", "BSEB").forEach { b ->
                                        FilterChip(
                                            selected = targetBoard == b,
                                            onClick = { targetBoard = b },
                                            label = { Text(b) }
                                        )
                                    }
                                }
                            }
                        }
                        item {
                            Text("Category", style = MaterialTheme.typography.labelSmall)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(CoachingCatalog.announcementCategories) { (code, label) ->
                                    FilterChip(
                                        selected = category == code,
                                        onClick = { category = code },
                                        label = { Text(label.removeSuffix(" Notice").removeSuffix(" Announcement")) }
                                    )
                                }
                            }
                        }
                        item {
                            OutlinedTextField(
                                value = title,
                                onValueChange = { title = it },
                                label = { Text("Notification Title") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("send_notif_title_input")
                            )
                        }
                        item {
                            OutlinedTextField(
                                value = message,
                                onValueChange = { message = it },
                                label = { Text("Message") },
                                minLines = 3,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("send_notif_message_input")
                            )
                        }
                        item {
                            Button(
                                onClick = {
                                    onSendNotification(
                                        title.trim(),
                                        message.trim(),
                                        category,
                                        audience,
                                        if (audience == "CLASS") targetClass else "All",
                                        if (audience == "CLASS") targetBoard else "ALL",
                                        GkcNotificationHelper.routeForCategory(category),
                                        account.fullName.ifBlank { "GKC Faculty" },
                                        account.role
                                    )
                                    title = ""
                                    message = ""
                                    selectedTab = 2
                                },
                                enabled = title.trim().length >= 2 && message.trim().length >= 2,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("send_notif_submit_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Send Notification")
                            }
                        }
                    }
                }

                else -> {
                    if (history.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            EmptyStateCard(
                                title = "No broadcast history yet",
                                subtitle = "Manual and automatic coaching alerts sent to students appear here."
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(history, key = { it.id }) { h ->
                                Card(
                                    shape = MaterialTheme.shapes.medium,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Filled.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text(h.title, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.primaryContainer
                                            ) {
                                                Text(
                                                    "${h.recipientCount} sent",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(h.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            "${formatNoticeCategory(h.category)} • ${h.targetAudience} (${h.targetClass}/${h.targetBoard}) • ${formatTimestampSeconds(h.createdAt?.seconds)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContactUsScreen(
    account: UserAccount,
    appSettings: AppSetting,
    enquiriesState: UiState<List<AdmissionEnquiry>>,
    onSubmitEnquiry: (
        studentName: String,
        parentName: String,
        contactNumber: String,
        className: String,
        board: String,
        message: String
    ) -> Unit,
    onUpdateEnquiryStatus: (String, String) -> Unit,
    onOpenLocation: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler { onBack() }
    val context = LocalContext.current
    val role = UserRole.fromRaw(account.role)
    val isTeacherOrAdmin = role == UserRole.TEACHER || role == UserRole.ADMIN
    val enquiries = (enquiriesState as? UiState.Success)?.data.orEmpty()

    var studentName by remember(account.fullName) { mutableStateOf(account.fullName) }
    var parentName by remember { mutableStateOf("") }
    var contactNumber by remember(account.mobileNumber) { mutableStateOf(account.mobileNumber) }
    var selectedClass by remember(account.className) {
        mutableStateOf(account.className.takeIf { it in CoachingCatalog.classesList } ?: "Class 10")
    }
    var selectedBoard by remember(account.board) {
        mutableStateOf(if (account.board == "BSEB") "BSEB" else "CBSE")
    }
    var message by remember { mutableStateOf("") }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = { Text("Contact & Admission") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("contact_back_btn")) {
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
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = GkcNavy),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text(appSettings.instituteName, style = MaterialTheme.typography.headlineSmall, color = GkcGold)
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (appSettings.admissionOpen) GkcTealSuccess else MaterialTheme.colorScheme.error
                            ) {
                                Text(
                                    if (appSettings.admissionOpen) "Admissions Open" else "Admissions Closed",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(appSettings.tagline, style = MaterialTheme.typography.bodyMedium, color = Color.White)
                        Spacer(Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.Top) {
                            Icon(Icons.Filled.LocationOn, contentDescription = null, tint = GkcGold, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(appSettings.address, style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, tint = GkcGold, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Office Hours: ${appSettings.officeHours}", style = MaterialTheme.typography.bodySmall, color = Color.White.copy(alpha = 0.9f))
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Phone, contentDescription = null, tint = GkcGold, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(appSettings.contactPhone, style = MaterialTheme.typography.bodySmall, color = Color.White)
                        }
                        if (appSettings.contactEmail.isNotBlank()) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Email, contentDescription = null, tint = GkcGold, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(appSettings.contactEmail, style = MaterialTheme.typography.bodySmall, color = Color.White)
                            }
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${appSettings.contactPhone}")))
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("contact_call_btn")
                    ) {
                        Icon(Icons.Filled.Phone, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Call")
                    }
                    OutlinedButton(
                        onClick = { CoachingLocationHelper.openMapsDirections(context, appSettings.instituteName, appSettings.address) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("contact_directions_btn")
                    ) {
                        Icon(Icons.Filled.Directions, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Directions")
                    }
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { CoachingLocationHelper.copyAddress(context, appSettings.instituteName, appSettings.address) },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Copy", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = { CoachingLocationHelper.shareLocation(context, appSettings.instituteName, appSettings.address) },
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Share", maxLines = 1)
                    }
                    TextButton(onClick = onOpenLocation, modifier = Modifier.height(48.dp)) {
                        Text("Map")
                    }
                }
            }

            if (!isTeacherOrAdmin) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text("Admission Enquiry Form", style = MaterialTheme.typography.titleLarge)
                            Text(
                                "Submit your details to enquire about batches for Classes 1–12 (CBSE / BSEB).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedTextField(
                                value = studentName,
                                onValueChange = { studentName = it },
                                label = { Text("Student Full Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("enquiry_student_name")
                            )
                            OutlinedTextField(
                                value = parentName,
                                onValueChange = { parentName = it },
                                label = { Text("Parent / Guardian Name (Optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = contactNumber,
                                onValueChange = { contactNumber = it },
                                label = { Text("Contact Phone Number") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("enquiry_phone")
                            )
                            Text("Class (1–12)", style = MaterialTheme.typography.labelSmall)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(CoachingCatalog.classesList) { c ->
                                    FilterChip(
                                        selected = selectedClass == c,
                                        onClick = { selectedClass = c },
                                        label = { Text(c.removePrefix("Class ")) }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CoachingCatalog.boardsList.forEach { b ->
                                    FilterChip(
                                        selected = selectedBoard == b,
                                        onClick = { selectedBoard = b },
                                        label = { Text(b) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = message,
                                onValueChange = { message = it },
                                label = { Text("Message / Batch Preference (Optional)") },
                                minLines = 2,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    onSubmitEnquiry(
                                        studentName.trim(),
                                        parentName.trim(),
                                        contactNumber.trim(),
                                        selectedClass,
                                        selectedBoard,
                                        message.trim()
                                    )
                                    parentName = ""
                                    message = ""
                                },
                                enabled = studentName.trim().length >= 2 && contactNumber.trim().length >= 6,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp)
                                    .testTag("enquiry_submit_btn")
                            ) {
                                Text("Submit Admission Enquiry")
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    if (isTeacherOrAdmin) "Admission Enquiries (${enquiries.size})" else "My Enquiries (${enquiries.size})",
                    style = MaterialTheme.typography.titleMedium
                )
            }

            if (enquiries.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No enquiries yet",
                        subtitle = if (isTeacherOrAdmin) "Student admission enquiries will appear here in real time."
                        else "Your submitted enquiries and their follow-up status appear here."
                    )
                }
            } else {
                items(enquiries, key = { it.id }) { eq ->
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(eq.studentName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = when (eq.status) {
                                        "ENROLLED" -> GkcTealSuccess
                                        "CONTACTED" -> GkcGold
                                        else -> MaterialTheme.colorScheme.primaryContainer
                                    }
                                ) {
                                    Text(
                                        eq.status,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (eq.status == "ENROLLED") Color.White else GkcNavy,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Text(
                                "${eq.className} • ${eq.board} • Phone: ${eq.contactNumber}" +
                                    (eq.parentName.takeIf { it.isNotBlank() }?.let { " • Parent: $it" } ?: ""),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (eq.message.isNotBlank()) {
                                Text(eq.message, style = MaterialTheme.typography.bodySmall)
                            }
                            if (role == UserRole.ADMIN) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    listOf("NEW", "CONTACTED", "ENROLLED").forEach { st ->
                                        FilterChip(
                                            selected = eq.status == st,
                                            onClick = { onUpdateEnquiryStatus(eq.id, st) },
                                            label = { Text(st) }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
