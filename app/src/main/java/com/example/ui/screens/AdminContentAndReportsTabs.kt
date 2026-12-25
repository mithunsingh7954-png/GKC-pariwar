package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Announcement
import com.example.data.Assignment
import com.example.data.CoachingCatalog
import com.example.data.ExamResult
import com.example.data.Examination
import com.example.data.Homework
import com.example.data.HomeworkSubmission
import com.example.data.StudyMaterial
import com.example.data.Submission
import com.example.ui.theme.GkcGold
import com.example.ui.theme.GkcGoldContainer
import com.example.ui.theme.GkcNavy
import com.example.ui.theme.GkcTealSuccess

@Composable
internal fun AdminMaterialsTab(
    materials: List<StudyMaterial>,
    onEditMaterial: (StudyMaterial) -> Unit,
    onSetMaterialPublished: (String, Boolean) -> Unit,
    onDeleteMaterial: (String) -> Unit
) {
    var typeFilter by remember { mutableStateOf("ALL") }
    var boardFilter by remember { mutableStateOf("ALL") }
    var classFilter by remember { mutableStateOf("All") }
    var pendingDelete by remember { mutableStateOf<StudyMaterial?>(null) }

    val filtered = remember(materials, typeFilter, boardFilter, classFilter) {
        materials.filter { m ->
            val tOk = typeFilter == "ALL" || m.materialType.equals(typeFilter, ignoreCase = true)
            val bOk = boardFilter == "ALL" || m.board.equals(boardFilter, ignoreCase = true)
            val cOk = classFilter == "All" || m.className.equals(classFilter, ignoreCase = true)
            tOk && bOk && cOk
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf("ALL", "PDF", "IMAGE", "VIDEO", "DOC", "NOTE")) { t ->
                    FilterChip(selected = typeFilter == t, onClick = { typeFilter = t }, label = { Text(t) })
                }
            }
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(listOf("ALL", "CBSE", "BSEB")) { b ->
                    FilterChip(selected = boardFilter == b, onClick = { boardFilter = b }, label = { Text(b) })
                }
                item {
                    FilterChip(selected = classFilter == "All", onClick = { classFilter = "All" }, label = { Text("All Cls") })
                }
                items(CoachingCatalog.classesList) { c ->
                    FilterChip(selected = classFilter == c, onClick = { classFilter = c }, label = { Text(c.removePrefix("Class ")) })
                }
            }
            Text("Showing ${filtered.size} of ${materials.size} material(s)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (filtered.isEmpty()) {
            item { EmptyStateCard(title = "No study materials found", subtitle = "Adjust filters or upload materials from the Study tab.") }
        } else {
            items(filtered, key = { it.id }) { m ->
                Card(
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(m.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text(
                                "${m.materialType} • ${m.subject} • ${m.className} (${m.board})",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                "By ${m.teacherName.ifBlank { "Faculty" }} • ${if (m.published) "Published" else "Draft"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (m.published) GkcTealSuccess else MaterialTheme.colorScheme.error
                            )
                        }
                        IconButton(onClick = { onEditMaterial(m) }, modifier = Modifier.testTag("admin_edit_mat_${m.id}")) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit material")
                        }
                        IconButton(
                            onClick = { onSetMaterialPublished(m.id, !m.published) },
                            modifier = Modifier.testTag("admin_toggle_mat_${m.id}")
                        ) {
                            Icon(
                                if (m.published) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                                contentDescription = if (m.published) "Unpublish material" else "Publish material",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = { pendingDelete = m }, modifier = Modifier.testTag("admin_del_mat_${m.id}")) {
                            Icon(Icons.Filled.Delete, contentDescription = "Delete material", tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete Study Material?") },
            text = { Text("Permanently remove \"${target.title}\" (${target.className}, ${target.board})? Metadata in Firestore will be deleted immediately.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = {
                        onDeleteMaterial(target.id)
                        pendingDelete = null
                    }
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } }
        )
    }
}

@Composable
internal fun AdminAcademicsTab(
    homeworkList: List<Homework>,
    homeworkSubmissions: List<HomeworkSubmission>,
    assignments: List<Assignment>,
    assignmentSubmissions: List<Submission>,
    examinations: List<Examination>,
    results: List<ExamResult>,
    onSetHomeworkPublished: (String, Boolean) -> Unit,
    onDeleteHomework: (String) -> Unit,
    onSetAssignmentPublished: (String, Boolean) -> Unit,
    onDeleteAssignment: (String) -> Unit,
    onSetExamStatus: (String, Boolean, Boolean, Boolean) -> Unit,
    onDeleteExam: (String) -> Unit
) {
    var subTab by remember { mutableIntStateOf(0) }
    var deleteConfirm by remember { mutableStateOf<Triple<String, String, () -> Unit>?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = subTab == 0, onClick = { subTab = 0 }, label = { Text("Homework (${homeworkList.size})") })
                FilterChip(selected = subTab == 1, onClick = { subTab = 1 }, label = { Text("Assignments (${assignments.size})") })
                FilterChip(selected = subTab == 2, onClick = { subTab = 2 }, label = { Text("Exams (${examinations.size})") })
            }
        }
        when (subTab) {
            0 -> {
                if (homeworkList.isEmpty()) {
                    item { EmptyStateCard(title = "No homework posted", subtitle = "Homework created by teachers appears here for moderation.") }
                } else {
                    items(homeworkList, key = { it.id }) { hw ->
                        val subs = homeworkSubmissions.count { it.homeworkId == hw.id }
                        Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(hw.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${hw.subject} • ${hw.className} (${hw.board}) • Due ${hw.dueDateLabel}", style = MaterialTheme.typography.bodySmall)
                                    Text("$subs submission(s) • ${if (hw.published) "Published" else "Draft"}", style = MaterialTheme.typography.labelSmall, color = GkcTealSuccess)
                                }
                                IconButton(onClick = { onSetHomeworkPublished(hw.id, !hw.published) }) {
                                    Icon(if (hw.published) Icons.Filled.Visibility else Icons.Filled.VisibilityOff, contentDescription = "Toggle homework publish")
                                }
                                IconButton(onClick = { deleteConfirm = Triple("Homework", hw.title) { onDeleteHomework(hw.id) } }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete homework", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
            1 -> {
                if (assignments.isEmpty()) {
                    item { EmptyStateCard(title = "No assignments posted", subtitle = "Assignments created by teachers appear here.") }
                } else {
                    items(assignments, key = { it.id }) { asg ->
                        val subs = assignmentSubmissions.count { it.assignmentId == asg.id }
                        val graded = assignmentSubmissions.count { it.assignmentId == asg.id && it.status == "GRADED" }
                        Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(asg.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${asg.subject} • ${asg.className} (${asg.board}) • ${asg.maxMarks} marks", style = MaterialTheme.typography.bodySmall)
                                    Text("$subs submission(s) ($graded graded) • ${if (asg.published) "Published" else "Draft"}", style = MaterialTheme.typography.labelSmall, color = GkcTealSuccess)
                                }
                                IconButton(onClick = { onSetAssignmentPublished(asg.id, !asg.published) }) {
                                    Icon(if (asg.published) Icons.Filled.Visibility else Icons.Filled.VisibilityOff, contentDescription = "Toggle assignment publish")
                                }
                                IconButton(onClick = { deleteConfirm = Triple("Assignment", asg.title) { onDeleteAssignment(asg.id) } }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete assignment", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
            else -> {
                if (examinations.isEmpty()) {
                    item { EmptyStateCard(title = "No examinations created", subtitle = "Online tests and class-wise results appear here.") }
                } else {
                    items(examinations, key = { it.id }) { ex ->
                        val exResults = results.filter { it.examId == ex.id }
                        val avgPct = if (exResults.isNotEmpty()) exResults.map { it.percentage }.average().toInt() else 0
                        Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(ex.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    Text("${ex.subject} • ${ex.className} (${ex.board}) • ${ex.totalMarks} marks", style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        "${exResults.size} attempt(s) • Avg $avgPct% • ${if (ex.published) "Live" else "Hidden"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = GkcTealSuccess
                                    )
                                }
                                IconButton(onClick = { onSetExamStatus(ex.id, !ex.published, ex.closed, ex.resultsPublished) }) {
                                    Icon(if (ex.published) Icons.Filled.Visibility else Icons.Filled.VisibilityOff, contentDescription = "Toggle exam publish")
                                }
                                IconButton(onClick = { deleteConfirm = Triple("Examination", ex.title) { onDeleteExam(ex.id) } }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete exam", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    deleteConfirm?.let { (kind, title, action) ->
        AlertDialog(
            onDismissRequest = { deleteConfirm = null },
            title = { Text("Delete $kind?") },
            text = { Text("Permanently remove \"$title\"? This cannot be undone.") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = { action(); deleteConfirm = null }
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteConfirm = null }) { Text("Cancel") } }
        )
    }
}

@Composable
internal fun AdminNoticesTab(
    announcements: List<Announcement>,
    onOpenCreateNotice: () -> Unit,
    onUpdateNotice: (String, String, String, String, String, String, String, String, String, String, Boolean) -> Unit,
    onToggleNoticePublished: (String, Boolean) -> Unit,
    onDeleteNotice: (String) -> Unit
) {
    var categoryFilter by remember { mutableStateOf("ALL") }
    var editingNotice by remember { mutableStateOf<Announcement?>(null) }
    var pendingDelete by remember { mutableStateOf<Announcement?>(null) }

    val filtered = remember(announcements, categoryFilter) {
        if (categoryFilter == "ALL") announcements else announcements.filter { it.category == categoryFilter }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = GkcGoldContainer.copy(alpha = 0.65f)),
                border = BorderStroke(1.dp, GkcGold),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    "Notice Scheduling Note: Scheduled future publishing requires a server-side scheduler (Cloud Functions on Blaze plan). On Spark Plan, save notices as drafts and publish when ready.",
                    style = MaterialTheme.typography.bodySmall,
                    color = GkcNavy,
                    modifier = Modifier.padding(12.dp)
                )
            }
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = onOpenCreateNotice,
                modifier = Modifier.fillMaxWidth().testTag("admin_create_notice_btn")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Create & Send Notice")
            }
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item { FilterChip(selected = categoryFilter == "ALL", onClick = { categoryFilter = "ALL" }, label = { Text("All (${announcements.size})") }) }
                items(CoachingCatalog.announcementCategories) { (code, label) ->
                    FilterChip(
                        selected = categoryFilter == code,
                        onClick = { categoryFilter = code },
                        label = { Text(label.removeSuffix(" Notice").removeSuffix(" Announcement")) }
                    )
                }
            }
        }
        items(filtered, key = { it.id }) { n ->
            Card(border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline), modifier = Modifier.fillMaxWidth()) {
                Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(n.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(n.message, style = MaterialTheme.typography.bodySmall, maxLines = 2, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            "${n.category} • ${n.targetClass} (${n.targetBoard}) • ${if (n.published) "Published" else "Draft"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (n.published) GkcTealSuccess else MaterialTheme.colorScheme.error
                        )
                    }
                    IconButton(onClick = { editingNotice = n }, modifier = Modifier.testTag("admin_edit_notice_${n.id}")) {
                        Icon(Icons.Filled.Edit, contentDescription = "Edit notice")
                    }
                    IconButton(onClick = { onToggleNoticePublished(n.id, !n.published) }) {
                        Icon(if (n.published) Icons.Filled.Visibility else Icons.Filled.VisibilityOff, contentDescription = "Toggle notice publish")
                    }
                    IconButton(onClick = { pendingDelete = n }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Delete notice", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    editingNotice?.let { target ->
        var title by remember { mutableStateOf(target.title) }
        var msg by remember { mutableStateOf(target.message) }
        var cat by remember { mutableStateOf(target.category) }
        var cls by remember { mutableStateOf(target.targetClass) }
        var board by remember { mutableStateOf(target.targetBoard) }
        var priority by remember { mutableStateOf(target.priority) }
        var date by remember { mutableStateOf(target.noticeDate) }
        var attachUrl by remember { mutableStateOf(target.attachmentUrl) }
        var attachName by remember { mutableStateOf(target.attachmentName) }
        var published by remember { mutableStateOf(target.published) }

        AlertDialog(
            onDismissRequest = { editingNotice = null },
            title = { Text("Edit Notice") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") })
                    OutlinedTextField(value = msg, onValueChange = { msg = it }, label = { Text("Description") }, minLines = 3)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(CoachingCatalog.announcementCategories) { (code, lbl) ->
                            FilterChip(selected = cat == code, onClick = { cat = code }, label = { Text(lbl.removeSuffix(" Notice").removeSuffix(" Announcement")) })
                        }
                    }
                    OutlinedTextField(value = cls, onValueChange = { cls = it }, label = { Text("Target Class (All or Class 1..12)") })
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("ALL", "CBSE", "BSEB").forEach { b ->
                            FilterChip(selected = board == b, onClick = { board = b }, label = { Text(b) })
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("NORMAL", "URGENT").forEach { p ->
                            FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p) })
                        }
                    }
                    OutlinedTextField(value = date, onValueChange = { date = it }, label = { Text("Notice Date") })
                    OutlinedTextField(value = attachName, onValueChange = { attachName = it }, label = { Text("Attachment Name (optional)") })
                    OutlinedTextField(value = attachUrl, onValueChange = { attachUrl = it }, label = { Text("Attachment URL (optional)") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Published", modifier = Modifier.weight(1f))
                        Switch(checked = published, onCheckedChange = { published = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateNotice(target.id, title, msg, cat, cls, board, priority, date, attachUrl, attachName, published)
                        editingNotice = null
                    },
                    enabled = title.trim().length >= 2 && msg.trim().length >= 2
                ) { Text("Save Notice") }
            },
            dismissButton = { TextButton(onClick = { editingNotice = null }) { Text("Cancel") } }
        )
    }

    pendingDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete Notice?") },
            text = { Text("Remove \"${target.title}\" permanently from the Notice Board?") },
            confirmButton = {
                Button(
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    onClick = { onDeleteNotice(target.id); pendingDelete = null }
                ) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } }
        )
    }
}
