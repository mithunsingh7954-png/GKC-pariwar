package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ChevronLeft
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.CoachingCatalog
import com.example.data.FirebaseStorageHelper
import com.example.data.MaterialType
import com.example.data.StorageFolder
import com.example.data.StudyMaterial
import com.example.data.UserAccount
import com.example.data.UserRole
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.GkcGold
import com.example.ui.theme.GkcNavy
import com.example.ui.theme.GkcTealSuccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudyMaterialsScreen(
    strings: AppStrings,
    account: UserAccount,
    materials: List<StudyMaterial>,
    downloadedIds: Set<String>,
    searchQuery: String,
    classFilter: String,
    subjectFilter: String,
    typeFilter: String,
    isBusy: Boolean,
    showUploadSheetExternal: Boolean,
    onDismissUploadSheetExternal: () -> Unit,
    onSearchChange: (String) -> Unit,
    onClassFilterChange: (String) -> Unit,
    onSubjectFilterChange: (String) -> Unit,
    onTypeFilterChange: (String) -> Unit,
    onToggleDownload: (String) -> Unit,
    onUploadMaterial: (
        title: String,
        description: String,
        chapter: String,
        materialType: String,
        className: String,
        board: String,
        subject: String,
        fileUrl: String,
        fileName: String,
        fileSizeLabel: String,
        contentPreview: String,
        published: Boolean
    ) -> Unit,
    onUpdateMaterial: (
        materialId: String,
        title: String,
        description: String,
        chapter: String,
        materialType: String,
        className: String,
        board: String,
        subject: String,
        fileUrl: String,
        fileName: String,
        fileSizeLabel: String,
        contentPreview: String,
        published: Boolean
    ) -> Unit,
    onTogglePublish: (materialId: String, published: Boolean) -> Unit,
    onDeleteMaterial: (String) -> Unit
) {
    val context = LocalContext.current
    val role = UserRole.fromRaw(account.role)
    val isTeacherOrAdmin = role == UserRole.TEACHER || role == UserRole.ADMIN
    var showDownloadsOnly by remember { mutableStateOf(false) }
    var showUploadModal by remember { mutableStateOf(false) }
    var editingMaterial by remember { mutableStateOf<StudyMaterial?>(null) }
    var viewingMaterial by remember { mutableStateOf<StudyMaterial?>(null) }

    val displayed = if (showDownloadsOnly) {
        materials.filter { downloadedIds.contains(it.id) }
    } else {
        materials
    }

    Scaffold(
        floatingActionButton = {
            if (isTeacherOrAdmin) {
                FloatingActionButton(
                    onClick = { showUploadModal = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("materials_upload_fab")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = strings.uploadMaterial)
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
            // Header, Search & Filters
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isTeacherOrAdmin) strings.uploadMaterial else strings.studyMaterials,
                            style = MaterialTheme.typography.headlineSmall
                        )
                        if (!isTeacherOrAdmin) {
                            Text(
                                text = "Scoped to ${account.className} • ${account.board}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    if (isTeacherOrAdmin) {
                        Button(
                            onClick = { showUploadModal = true },
                            modifier = Modifier.testTag("materials_header_upload_btn")
                        ) {
                            Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Upload")
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = { Text(strings.searchMaterialsHint) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("materials_search_input")
                )
                Spacer(Modifier.height(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !showDownloadsOnly,
                        onClick = { showDownloadsOnly = false },
                        label = { Text("${strings.allMaterialsTab} (${materials.size})") },
                        modifier = Modifier.height(40.dp)
                    )
                    FilterChip(
                        selected = showDownloadsOnly,
                        onClick = { showDownloadsOnly = true },
                        leadingIcon = {
                            Icon(Icons.Filled.DownloadDone, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text("${strings.downloadsTab} (${downloadedIds.size})") },
                        modifier = Modifier.height(40.dp)
                    )
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 8.dp)
                ) {
                    item {
                        FilterChip(
                            selected = typeFilter == "All",
                            onClick = { onTypeFilterChange("All") },
                            label = { Text("All Types") }
                        )
                    }
                    items(MaterialType.entries) { mt ->
                        FilterChip(
                            selected = typeFilter == mt.value,
                            onClick = { onTypeFilterChange(mt.value) },
                            label = { Text(mt.displayLabel) }
                        )
                    }
                }

                if (isTeacherOrAdmin) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = classFilter == "All",
                                onClick = { onClassFilterChange("All") },
                                label = { Text("All Classes") }
                            )
                        }
                        items(CoachingCatalog.classesList) { cls ->
                            FilterChip(
                                selected = classFilter == cls,
                                onClick = { onClassFilterChange(cls) },
                                label = { Text(cls) }
                            )
                        }
                    }
                }

                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(top = 6.dp)
                ) {
                    item {
                        FilterChip(
                            selected = subjectFilter == "All",
                            onClick = { onSubjectFilterChange("All") },
                            label = { Text("All Subjects") }
                        )
                    }
                    items(CoachingCatalog.subjectsList) { subj ->
                        FilterChip(
                            selected = subjectFilter == subj,
                            onClick = { onSubjectFilterChange(subj) },
                            label = { Text(subj) }
                        )
                    }
                }
            }

            if (displayed.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    EmptyStateCard(
                        title = if (showDownloadsOnly) "No saved materials" else strings.noDataTitle,
                        subtitle = if (showDownloadsOnly) {
                            "Bookmark any PDF, image, doc, or note to keep it in your saved library."
                        } else if (isTeacherOrAdmin) {
                            "Tap Upload to publish PDFs, documents, videos, images, or written notes."
                        } else {
                            "Published study materials for ${account.className} (${account.board}) will appear here."
                        }
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(displayed, key = { it.id }) { item ->
                        val isSaved = downloadedIds.contains(item.id)
                        val canManage = isTeacherOrAdmin && (item.teacherId == account.userId || role == UserRole.ADMIN)
                        MaterialItemCard(
                            item = item,
                            isSaved = isSaved,
                            canManage = canManage,
                            isTeacherOrAdmin = isTeacherOrAdmin,
                            onOpen = { viewingMaterial = item },
                            onToggleDownload = { onToggleDownload(item.id) },
                            onEdit = { editingMaterial = item },
                            onTogglePublish = { onTogglePublish(item.id, !item.published) },
                            onDelete = { onDeleteMaterial(item.id) }
                        )
                    }
                    item { Spacer(Modifier.height(72.dp)) }
                }
            }
        }
    }

    if (showUploadModal || showUploadSheetExternal) {
        UploadStudyMaterialSheet(
            initial = null,
            isBusy = isBusy,
            onDismiss = {
                showUploadModal = false
                onDismissUploadSheetExternal()
            },
            onSubmit = { title, desc, chapter, type, cls, board, subj, url, fileName, sizeLabel, preview, pub ->
                onUploadMaterial(title, desc, chapter, type, cls, board, subj, url, fileName, sizeLabel, preview, pub)
                showUploadModal = false
                onDismissUploadSheetExternal()
            }
        )
    }

    editingMaterial?.let { existing ->
        UploadStudyMaterialSheet(
            initial = existing,
            isBusy = isBusy,
            onDismiss = { editingMaterial = null },
            onSubmit = { title, desc, chapter, type, cls, board, subj, url, fileName, sizeLabel, preview, pub ->
                onUpdateMaterial(existing.id, title, desc, chapter, type, cls, board, subj, url, fileName, sizeLabel, preview, pub)
                editingMaterial = null
            }
        )
    }

    viewingMaterial?.let { mat ->
        MaterialViewerDialog(
            material = mat,
            onDismiss = { viewingMaterial = null },
            onOpenExternalUrl = { url ->
                runCatching {
                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                }
            }
        )
    }
}

@Composable
private fun MaterialItemCard(
    item: StudyMaterial,
    isSaved: Boolean,
    canManage: Boolean,
    isTeacherOrAdmin: Boolean,
    onOpen: () -> Unit,
    onToggleDownload: () -> Unit,
    onEdit: () -> Unit,
    onTogglePublish: () -> Unit,
    onDelete: () -> Unit
) {
    val icon = when (MaterialType.fromRaw(item.materialType)) {
        MaterialType.PDF -> Icons.Filled.PictureAsPdf
        MaterialType.IMAGE -> Icons.Filled.Image
        MaterialType.DOC -> Icons.Filled.Description
        MaterialType.VIDEO -> Icons.Filled.PlayCircle
        MaterialType.NOTE -> Icons.Filled.Article
    }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("material_card_${item.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(icon, contentDescription = item.materialType, tint = MaterialTheme.colorScheme.primary)
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(item.title, style = MaterialTheme.typography.titleMedium)
                    Text(
                        buildString {
                            append("${item.subject} • ${item.className} (${item.board})")
                            if (item.chapter.isNotBlank()) append(" • Ch: ${item.chapter}")
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onToggleDownload) {
                    Icon(
                        imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                        contentDescription = "Save material",
                        tint = if (isSaved) GkcGold else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (isTeacherOrAdmin) {
                Spacer(Modifier.height(6.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (item.published) GkcTealSuccess.copy(alpha = 0.14f) else Color(0xFFFFF3CD)
                    ) {
                        Text(
                            text = if (item.published) "Published" else "Draft (Hidden)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (item.published) GkcTealSuccess else Color(0xFF8A5A00),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (canManage) {
                        TextButton(onClick = onTogglePublish, modifier = Modifier.height(34.dp)) {
                            Icon(
                                imageVector = if (item.published) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(if (item.published) "Unpublish" else "Publish", style = MaterialTheme.typography.labelSmall)
                        }
                        IconButton(onClick = onEdit, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Filled.Edit, contentDescription = "Edit material", modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = onDelete, modifier = Modifier.size(34.dp)) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Delete material",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (item.description.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = buildString {
                        append("By ${item.teacherName}")
                        if (item.fileSizeLabel.isNotBlank()) append(" • ${item.fileSizeLabel}")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(onClick = onOpen, modifier = Modifier.height(38.dp)) {
                    Icon(Icons.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Preview")
                }
            }
        }
    }
}

@Composable
private fun MaterialViewerDialog(
    material: StudyMaterial,
    onDismiss: () -> Unit,
    onOpenExternalUrl: (String) -> Unit
) {
    val context = LocalContext.current
    val decodedBitmap = remember(material.contentPreview) {
        if (material.materialType == "IMAGE" && material.contentPreview.startsWith("data:image")) {
            runCatching {
                val b64 = material.contentPreview.substringAfter("base64,")
                val bytes = Base64.decode(b64, Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            }.getOrNull()
        } else null
    }

    var pdfLoading by remember(material.id) { mutableStateOf(false) }
    var pdfError by remember(material.id) { mutableStateOf<String?>(null) }
    var pdfFile by remember(material.id) { mutableStateOf<File?>(null) }
    var pdfPageIndex by remember(material.id) { mutableIntStateOf(0) }
    var pdfPageCount by remember(material.id) { mutableIntStateOf(0) }
    var pdfPageBitmap by remember(material.id) { mutableStateOf<Bitmap?>(null) }

    val looksLikePdfUrl = material.materialType == "PDF" &&
        material.fileUrl.startsWith("http", ignoreCase = true)

    LaunchedEffect(material.id, material.fileUrl) {
        if (looksLikePdfUrl) {
            pdfLoading = true
            pdfError = null
            FirebaseStorageHelper.downloadPdfToCache(context, material.fileUrl, material.id)
                .onSuccess { cached ->
                    pdfFile = cached
                }
                .onFailure { err ->
                    pdfError = err.localizedMessage ?: "Unable to render PDF inline; open the link below."
                }
            pdfLoading = false
        }
    }

    LaunchedEffect(pdfFile, pdfPageIndex) {
        val file = pdfFile ?: return@LaunchedEffect
        withContext(Dispatchers.IO) {
            runCatching {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        pdfPageCount = renderer.pageCount
                        if (renderer.pageCount > 0) {
                            val clamped = pdfPageIndex.coerceIn(0, renderer.pageCount - 1)
                            if (clamped != pdfPageIndex) pdfPageIndex = clamped
                            renderer.openPage(clamped).use { page ->
                                val bmp = Bitmap.createBitmap(
                                    (page.width * 2).coerceIn(400, 1200),
                                    (page.height * 2).coerceIn(500, 1600),
                                    Bitmap.Config.ARGB_8888
                                )
                                bmp.eraseColor(AndroidColor.WHITE)
                                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                pdfPageBitmap = bmp
                            }
                        }
                    }
                }
            }.onFailure { err ->
                pdfError = "PDF preview unavailable (${err.localizedMessage ?: "format"})."
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(material.title) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    buildString {
                        append("${material.materialType} • ${material.className} • ${material.subject} (${material.board})")
                        if (material.chapter.isNotBlank()) append("\nChapter: ${material.chapter}")
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (material.description.isNotBlank()) {
                    Text(material.description, style = MaterialTheme.typography.bodyMedium)
                }

                // Inline PDF Preview
                if (looksLikePdfUrl) {
                    when {
                        pdfLoading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp))
                                Text("Loading PDF preview...", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        pdfPageBitmap != null -> {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column {
                                    Image(
                                        bitmap = pdfPageBitmap!!.asImageBitmap(),
                                        contentDescription = "PDF Page ${pdfPageIndex + 1}",
                                        contentScale = ContentScale.FillWidth,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (pdfPageCount > 1) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                                .padding(horizontal = 8.dp, vertical = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            IconButton(
                                                onClick = { if (pdfPageIndex > 0) pdfPageIndex -= 1 },
                                                enabled = pdfPageIndex > 0
                                            ) {
                                                Icon(Icons.Filled.ChevronLeft, contentDescription = "Previous page")
                                            }
                                            Text(
                                                "Page ${pdfPageIndex + 1} / $pdfPageCount",
                                                style = MaterialTheme.typography.labelMedium
                                            )
                                            IconButton(
                                                onClick = { if (pdfPageIndex < pdfPageCount - 1) pdfPageIndex += 1 },
                                                enabled = pdfPageIndex < pdfPageCount - 1
                                            ) {
                                                Icon(Icons.Filled.ChevronRight, contentDescription = "Next page")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        pdfError != null -> {
                            Text(
                                pdfError.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                if (decodedBitmap != null) {
                    Image(
                        bitmap = decodedBitmap.asImageBitmap(),
                        contentDescription = material.title,
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                    )
                } else if (material.materialType == "IMAGE" && material.fileUrl.startsWith("http")) {
                    AsyncImage(
                        model = material.fileUrl,
                        contentDescription = material.title,
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                    )
                } else if (material.contentPreview.isNotBlank() && !material.contentPreview.startsWith("data:")) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = material.contentPreview,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                if (material.fileName.isNotBlank()) {
                    Text(
                        "File: ${material.fileName} (${material.fileSizeLabel})",
                        style = MaterialTheme.typography.labelSmall,
                        color = GkcTealSuccess
                    )
                }
                if (material.fileUrl.isNotBlank()) {
                    OutlinedButton(
                        onClick = { onOpenExternalUrl(material.fileUrl) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.OpenInNew, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Open / Download Resource")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UploadStudyMaterialSheet(
    initial: StudyMaterial? = null,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (
        title: String,
        description: String,
        chapter: String,
        materialType: String,
        className: String,
        board: String,
        subject: String,
        fileUrl: String,
        fileName: String,
        fileSizeLabel: String,
        contentPreview: String,
        published: Boolean
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember(initial) { mutableStateOf(initial?.title.orEmpty()) }
    var description by remember(initial) { mutableStateOf(initial?.description.orEmpty()) }
    var chapter by remember(initial) { mutableStateOf(initial?.chapter.orEmpty()) }
    var materialType by remember(initial) { mutableStateOf(initial?.materialType ?: "PDF") }
    var selectedClass by remember(initial) { mutableStateOf(initial?.className ?: "Class 10") }
    var selectedBoard by remember(initial) { mutableStateOf(initial?.board ?: "CBSE") }
    var selectedSubject by remember(initial) { mutableStateOf(initial?.subject ?: "Mathematics") }
    var fileUrl by remember(initial) { mutableStateOf(initial?.fileUrl.orEmpty()) }
    var fileName by remember(initial) { mutableStateOf(initial?.fileName.orEmpty()) }
    var fileSizeLabel by remember(initial) { mutableStateOf(initial?.fileSizeLabel.orEmpty()) }
    var contentPreview by remember(initial) { mutableStateOf(initial?.contentPreview.orEmpty()) }
    var published by remember(initial) { mutableStateOf(initial?.published ?: true) }
    var isUploadingToStorage by remember { mutableStateOf(false) }
    var uploadProgress by remember { mutableFloatStateOf(0f) }
    var storageStatusMessage by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val resolvedName = queryFileName(context, uri) ?: "selected_media"
            fileName = resolvedName
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null) {
                fileSizeLabel = "${(bytes.size / 1024).coerceAtLeast(1)} KB"
                if (materialType == "IMAGE") {
                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                    if (bmp != null) {
                        val scaled = Bitmap.createScaledBitmap(
                            bmp,
                            bmp.width.coerceAtMost(800),
                            (bmp.height * (bmp.width.coerceAtMost(800).toFloat() / bmp.width.coerceAtLeast(1))).toInt().coerceAtLeast(1),
                            true
                        )
                        val out = ByteArrayOutputStream()
                        scaled.compress(Bitmap.CompressFormat.JPEG, 70, out)
                        val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                        contentPreview = "data:image/jpeg;base64,$b64"
                    }
                }
            }
            val mime = context.contentResolver.getType(uri) ?: if (materialType == "VIDEO") "video/mp4" else "image/jpeg"
            isUploadingToStorage = true
            storageStatusMessage = null
            scope.launch {
                FirebaseStorageHelper.uploadFile(
                    context = context,
                    uri = uri,
                    folder = StorageFolder.STUDY_MATERIALS,
                    mimeType = mime,
                    fileName = resolvedName,
                    onProgress = { uploadProgress = it }
                ).onSuccess { res ->
                    fileUrl = res.downloadUrl
                    storageStatusMessage = "Uploaded to /study_materials/ ($resolvedName)"
                }.onFailure { err ->
                    storageStatusMessage = err.localizedMessage
                }
                isUploadingToStorage = false
            }
        }
    }

    val docPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val resolvedName = queryFileName(context, uri) ?: "notes_document.pdf"
            fileName = resolvedName
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null) {
                fileSizeLabel = "${(bytes.size / 1024).coerceAtLeast(1)} KB"
                if (resolvedName.endsWith(".txt", ignoreCase = true)) {
                    contentPreview = bytes.decodeToString().take(8000)
                }
            }
            val mime = context.contentResolver.getType(uri) ?: "application/pdf"
            isUploadingToStorage = true
            storageStatusMessage = null
            scope.launch {
                FirebaseStorageHelper.uploadFile(
                    context = context,
                    uri = uri,
                    folder = StorageFolder.STUDY_MATERIALS,
                    mimeType = mime,
                    fileName = resolvedName,
                    onProgress = { uploadProgress = it }
                ).onSuccess { res ->
                    fileUrl = res.downloadUrl
                    storageStatusMessage = "Uploaded to /study_materials/ ($resolvedName)"
                }.onFailure { err ->
                    storageStatusMessage = err.localizedMessage
                }
                isUploadingToStorage = false
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                if (initial == null) "Upload Study Material" else "Edit Study Material",
                style = MaterialTheme.typography.headlineSmall,
                color = GkcNavy
            )

            if (isBusy || isUploadingToStorage) {
                LinearProgressIndicator(
                    progress = { if (isUploadingToStorage && uploadProgress > 0f) uploadProgress else 0.4f },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            if (!storageStatusMessage.isNullOrBlank()) {
                Text(
                    text = storageStatusMessage.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (storageStatusMessage!!.startsWith("Uploaded")) GkcTealSuccess else MaterialTheme.colorScheme.error
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(MaterialType.entries) { mt ->
                    FilterChip(
                        selected = materialType == mt.value,
                        onClick = { materialType = mt.value },
                        label = { Text(mt.displayLabel) }
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Material Title (e.g., Quadratic Equations Notes)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("upload_material_title")
            )

            OutlinedTextField(
                value = chapter,
                onValueChange = { chapter = it },
                label = { Text("Chapter Name / Number (e.g., Chapter 4)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = description,
                onValueChange = { description = it },
                label = { Text("Description / Topics Covered") },
                modifier = Modifier.fillMaxWidth()
            )

            Text("Target Class (1–12)", style = MaterialTheme.typography.labelMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                item {
                    FilterChip(selected = selectedClass == "All", onClick = { selectedClass = "All" }, label = { Text("All") })
                }
                items(CoachingCatalog.classesList) { cls ->
                    FilterChip(
                        selected = selectedClass == cls,
                        onClick = { selectedClass = cls },
                        label = { Text(cls) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (CoachingCatalog.boardsList + "BOTH").forEach { b ->
                    FilterChip(
                        selected = selectedBoard == b,
                        onClick = { selectedBoard = b },
                        label = { Text(b) }
                    )
                }
            }

            Text("Subject", style = MaterialTheme.typography.labelMedium)
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(CoachingCatalog.subjectsList) { subj ->
                    FilterChip(
                        selected = selectedSubject == subj,
                        onClick = { selectedSubject = subj },
                        label = { Text(subj) }
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (materialType == "IMAGE" || materialType == "VIDEO") {
                    OutlinedButton(
                        onClick = {
                            val mediaType = if (materialType == "VIDEO") {
                                ActivityResultContracts.PickVisualMedia.VideoOnly
                            } else {
                                ActivityResultContracts.PickVisualMedia.ImageOnly
                            }
                            photoPicker.launch(PickVisualMediaRequest(mediaType))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Pick ${materialType.lowercase()}")
                    }
                } else if (materialType == "PDF" || materialType == "DOC") {
                    OutlinedButton(
                        onClick = {
                            docPicker.launch(
                                arrayOf(
                                    "application/pdf",
                                    "application/msword",
                                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                                    "text/plain"
                                )
                            )
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("Pick PDF / Doc")
                    }
                }
            }

            if (fileName.isNotBlank()) {
                Text(
                    "Attached: $fileName ($fileSizeLabel)",
                    style = MaterialTheme.typography.labelMedium,
                    color = GkcTealSuccess
                )
            }

            OutlinedTextField(
                value = fileUrl,
                onValueChange = { fileUrl = it },
                label = { Text("Resource URL (Storage / Drive / YouTube / PDF Link)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = if (contentPreview.startsWith("data:")) "" else contentPreview,
                onValueChange = { contentPreview = it },
                label = { Text("Written Study Notes / Formula Summary") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Publication Status", style = MaterialTheme.typography.titleSmall)
                    Text(
                        if (published) "Visible to matching Class & Board students" else "Saved as Draft (hidden from students)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = published, onCheckedChange = { published = it })
            }

            Button(
                onClick = {
                    onSubmit(
                        title, description, chapter, materialType, selectedClass,
                        selectedBoard, selectedSubject, fileUrl, fileName, fileSizeLabel, contentPreview, published
                    )
                },
                enabled = !isBusy && !isUploadingToStorage && title.trim().length >= 2,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("publish_material_button")
            ) {
                Text(
                    when {
                        isUploadingToStorage -> "Uploading..."
                        initial != null -> "Save Changes"
                        published -> "Publish Material"
                        else -> "Save Draft"
                    }
                )
            }
            Spacer(Modifier.height(20.dp))
        }
    }
}

fun queryFileName(context: android.content.Context, uri: Uri): String? {
    return runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (idx >= 0 && cursor.moveToFirst()) cursor.getString(idx) else null
        }
    }.getOrNull()
}
