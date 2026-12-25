package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.AiConfig
import com.example.data.AiConversation
import com.example.data.AiMessage
import com.example.data.AiUsage
import com.example.data.UserAccount
import com.example.data.UserRole
import com.example.ui.i18n.AppStrings
import com.example.ui.theme.GkcGold
import com.example.ui.theme.GkcNavy
import com.example.ui.theme.GkcTealSuccess
import com.example.viewmodel.AiChatUiState
import com.example.viewmodel.PendingAttachment
import com.example.viewmodel.UiState
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

private val DEVANAGARI_REGEX = Regex("[\\u0900-\\u097F]")

private enum class TtsPlaybackState { IDLE, PLAYING, PAUSED }

@Composable
fun AiAssistantScreen(
    strings: AppStrings,
    account: UserAccount,
    isOnline: Boolean,
    language: String,
    autoVoiceReply: Boolean,
    currentSessionId: String,
    aiConfig: AiConfig,
    usageToday: AiUsage?,
    conversationsState: UiState<List<AiConversation>>,
    messagesState: UiState<List<AiMessage>>,
    chatUiState: AiChatUiState,
    pendingAttachment: PendingAttachment?,
    onToggleLanguage: () -> Unit,
    onToggleAutoVoiceReply: () -> Unit,
    onAttachImage: (String, Bitmap) -> Unit,
    onAttachDocument: (String, ByteArray, String) -> Unit,
    onAttachAudio: (String, ByteArray, String) -> Unit,
    onClearAttachment: () -> Unit,
    onSendMessage: (String) -> Unit,
    onRegenerateMessage: (String?) -> Unit,
    onNewChat: () -> Unit,
    onClearChat: () -> Unit,
    onSelectSession: (String) -> Unit,
    onDeleteSession: (String) -> Unit,
    onOpenAiControls: () -> Unit,
    onDismissError: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val role = UserRole.fromRaw(account.role)
    val isTeacherOrAdmin = role == UserRole.TEACHER || role == UserRole.ADMIN
    val isStudentClassRestricted = role == UserRole.STUDENT &&
        aiConfig.disabledClasses.any { it.equals(account.className, ignoreCase = true) }
    val usedCount = usageToday?.requestCount ?: 0L
    val isQuotaReached = role != UserRole.ADMIN && usedCount >= aiConfig.dailyLimitPerUser
    val isInputLocked = !isOnline || !aiConfig.enabled || isStudentClassRestricted || isQuotaReached

    var inputText by remember { mutableStateOf("") }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var copiedMsgId by remember { mutableStateOf<String?>(null) }
    var lastAutoSpokenMsgId by remember(currentSessionId) { mutableStateOf<String?>(null) }
    var localError by remember { mutableStateOf<String?>(null) }
    val listState = rememberLazyListState()

    // Chunked Text-to-Speech state supporting Play / Pause / Resume / Stop
    var ttsReady by remember { mutableStateOf(false) }
    var speakingMessageId by remember { mutableStateOf<String?>(null) }
    var ttsState by remember { mutableStateOf(TtsPlaybackState.IDLE) }
    var ttsChunks by remember { mutableStateOf<List<String>>(emptyList()) }
    var ttsChunkIndex by remember { mutableIntStateOf(0) }
    var ttsChunkLang by remember { mutableStateOf("en") }

    // Speech-to-Text dictation state (live editable text)
    var isDictating by remember { mutableStateOf(false) }
    var dictationBaseText by remember { mutableStateOf("") }
    val mainHandler = remember { Handler(Looper.getMainLooper()) }

    // Voice note (MediaRecorder) state
    var isRecordingAudio by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var activeRecorder by remember { mutableStateOf<MediaRecorder?>(null) }
    var activeAudioFile by remember { mutableStateOf<File?>(null) }

    // Full-resolution Camera capture URI
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val tts = remember {
        var engine: TextToSpeech? = null
        engine = TextToSpeech(context) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
        }
        engine
    }

    fun speakChunkAt(msgId: String, chunks: List<String>, index: Int, lang: String) {
        if (!ttsReady || index !in chunks.indices) {
            speakingMessageId = null
            ttsState = TtsPlaybackState.IDLE
            ttsChunks = emptyList()
            ttsChunkIndex = 0
            return
        }
        tts.language = if (lang == "hi") Locale("hi", "IN") else Locale("en", "IN")
        speakingMessageId = msgId
        ttsState = TtsPlaybackState.PLAYING
        ttsChunkIndex = index
        tts.speak(chunks[index], TextToSpeech.QUEUE_FLUSH, null, "${msgId}__$index")
    }

    fun stopSpeech() {
        tts.stop()
        speakingMessageId = null
        ttsState = TtsPlaybackState.IDLE
        ttsChunks = emptyList()
        ttsChunkIndex = 0
    }

    fun pauseSpeech() {
        if (ttsState == TtsPlaybackState.PLAYING) {
            tts.stop()
            ttsState = TtsPlaybackState.PAUSED
        }
    }

    fun resumeSpeech() {
        val msgId = speakingMessageId
        if (ttsState == TtsPlaybackState.PAUSED && msgId != null && ttsChunks.isNotEmpty()) {
            speakChunkAt(msgId, ttsChunks, ttsChunkIndex, ttsChunkLang)
        }
    }

    val startSpeakingMessage: (AiMessage) -> Unit = { msg ->
        val chunks = splitForTtsChunks(msg.text)
        if (chunks.isNotEmpty() && ttsReady) {
            val isHindi = msg.language == "hi" || DEVANAGARI_REGEX.containsMatchIn(msg.text)
            ttsChunks = chunks
            ttsChunkLang = if (isHindi) "hi" else "en"
            speakChunkAt(msg.id, chunks, 0, ttsChunkLang)
        }
    }

    DisposableEffect(tts) {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {}

            override fun onDone(utteranceId: String?) {
                mainHandler.post {
                    val activeMsg = speakingMessageId ?: return@post
                    if (ttsState != TtsPlaybackState.PLAYING) return@post
                    val parsedIndex = utteranceId?.substringAfterLast("__")?.toIntOrNull()
                    val nextIndex = (parsedIndex ?: ttsChunkIndex) + 1
                    if (utteranceId?.startsWith("${activeMsg}__") == true && nextIndex < ttsChunks.size) {
                        speakChunkAt(activeMsg, ttsChunks, nextIndex, ttsChunkLang)
                    } else if (utteranceId?.startsWith("${activeMsg}__") == true) {
                        stopSpeech()
                    }
                }
            }

            @Deprecated("Deprecated in Java")
            override fun onError(utteranceId: String?) {
                mainHandler.post { stopSpeech() }
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                mainHandler.post { stopSpeech() }
            }
        })
        onDispose {
            tts.stop()
            tts.shutdown()
        }
    }

    // Live SpeechRecognizer
    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
        } else null
    }

    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isDictating = true
                localError = null
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isDictating = false
            }
            override fun onError(error: Int) {
                isDictating = false
                if (error != SpeechRecognizer.ERROR_CLIENT && error != SpeechRecognizer.ERROR_NO_MATCH) {
                    localError = if (language == "hi") {
                        "आवाज़ पहचान उपलब्ध नहीं हो सकी। कृपया टेक्स्ट टाइप करें या Voice Note चुनें।"
                    } else {
                        "Voice dictation could not recognize speech. Please edit text directly or use Voice Note."
                    }
                }
            }
            override fun onResults(results: Bundle?) {
                isDictating = false
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (text.isNotBlank()) {
                    inputText = if (dictationBaseText.isBlank()) text else "$dictationBaseText $text"
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (partial.isNotBlank()) {
                    inputText = if (dictationBaseText.isBlank()) partial else "$dictationBaseText $partial"
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose {
            runCatching { speechRecognizer?.destroy() }
        }
    }

    val startDictation: () -> Unit = {
        if (speechRecognizer == null) {
            localError = if (language == "hi") {
                "इस डिवाइस पर स्पीच रिकग्निशन उपलब्ध नहीं है। कृपया टाइप करें या Voice Note का उपयोग करें।"
            } else {
                "Voice dictation is not available on this device. Please type your question or use Voice Note."
            }
        } else {
            dictationBaseText = inputText.trim()
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (language == "hi") "hi-IN" else "en-IN")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            }
            runCatching {
                speechRecognizer.startListening(intent)
                isDictating = true
            }.onFailure {
                isDictating = false
                localError = "Unable to start voice recognition. Type your question below."
            }
        }
    }

    val stopDictation: () -> Unit = {
        runCatching { speechRecognizer?.stopListening() }
        isDictating = false
    }

    val stopRecordingAndAttach: () -> Unit = {
        val recorder = activeRecorder
        val file = activeAudioFile
        activeRecorder = null
        activeAudioFile = null
        isRecordingAudio = false
        val secs = recordingSeconds
        recordingSeconds = 0
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        if (file != null && file.exists()) {
            val bytes = runCatching { file.readBytes() }.getOrNull()
            runCatching { file.delete() }
            if (bytes != null && bytes.size > 512) {
                onAttachAudio("Voice Question (${secs.coerceAtLeast(1)}s)", bytes, "audio/mp4")
            } else {
                localError = "Voice recording was too short. Hold/speak a bit longer."
            }
        }
    }

    val startAudioRecording: () -> Unit = {
        runCatching {
            val outFile = File(context.cacheDir, "gkc_voice_${System.currentTimeMillis()}.m4a")
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(16000)
                setAudioEncodingBitRate(32000)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            activeAudioFile = outFile
            activeRecorder = recorder
            recordingSeconds = 0
            isRecordingAudio = true
            localError = null
        }.onFailure { err ->
            isRecordingAudio = false
            runCatching { activeRecorder?.release() }
            activeRecorder = null
            runCatching { activeAudioFile?.delete() }
            activeAudioFile = null
            localError = err.localizedMessage ?: "Microphone is unavailable on this device."
        }
    }

    LaunchedEffect(isRecordingAudio) {
        if (isRecordingAudio) {
            while (isRecordingAudio && recordingSeconds < 45) {
                delay(1000L)
                recordingSeconds += 1
            }
            if (isRecordingAudio && recordingSeconds >= 45) {
                stopRecordingAndAttach()
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { activeRecorder?.stop() }
            runCatching { activeRecorder?.release() }
            runCatching { activeAudioFile?.delete() }
        }
    }

    // Full-resolution Camera capture using FileProvider + TakePicture
    val cameraTakePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (success && uri != null) {
            decodeSampledBitmap(context, uri, 1280)?.let { bmp ->
                onAttachImage("Camera Photo", bmp)
            } ?: run {
                localError = "Could not read captured photo."
            }
        }
    }

    fun launchFullResCamera() {
        runCatching {
            val photoFile = File(context.cacheDir, "gkc_cam_${System.currentTimeMillis()}.jpg")
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
            pendingCameraUri = uri
            cameraTakePictureLauncher.launch(uri)
        }.onFailure {
            localError = "Camera could not be opened on this device."
        }
    }

    val cameraPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) launchFullResCamera()
        else localError = "Camera permission is required to capture textbook or homework photos."
    }

    var pendingAudioAction by remember { mutableStateOf("dictate") }
    val audioPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            if (pendingAudioAction == "dictate") startDictation()
            else startAudioRecording()
        } else {
            localError = "Microphone permission denied. You can still type your question below."
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            decodeSampledBitmap(context, uri, 1280)?.let { bmp ->
                onAttachImage("Gallery Image", bmp)
            } ?: run {
                localError = "Could not read selected image."
            }
        }
    }

    val documentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri) ?: "application/pdf"
            val name = runCatching {
                context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                    val idx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0 && c.moveToFirst()) c.getString(idx) else null
                }
            }.getOrNull() ?: "Study_Document.pdf"
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            }.getOrNull()
            if (bytes != null) {
                onAttachDocument(name, bytes, mime)
            } else {
                localError = "Could not read selected file."
            }
        }
    }

    val allMessages = (messagesState as? UiState.Success)?.data.orEmpty()
    val savedConversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val sessionMessages = remember(allMessages, currentSessionId) {
        allMessages.filter { it.conversationId == currentSessionId }
    }

    LaunchedEffect(sessionMessages.lastOrNull()?.id, autoVoiceReply, ttsReady, chatUiState) {
        val last = sessionMessages.lastOrNull()
        if (autoVoiceReply &&
            ttsReady &&
            chatUiState is AiChatUiState.Idle &&
            last != null &&
            last.sender == "assistant" &&
            last.id != lastAutoSpokenMsgId
        ) {
            lastAutoSpokenMsgId = last.id
            startSpeakingMessage(last)
        }
    }

    LaunchedEffect(sessionMessages.size, chatUiState) {
        val lastIndex = sessionMessages.size - 1
        if (chatUiState is AiChatUiState.Streaming || chatUiState is AiChatUiState.Loading) {
            if (sessionMessages.isNotEmpty()) {
                listState.animateScrollToItem(sessionMessages.size)
            }
        } else if (lastIndex >= 0) {
            listState.animateScrollToItem(lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Branded Header: GKC AI TEACHER
        Surface(
            color = GkcNavy,
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 8.dp, top = 8.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.gkc_ai_emblem_1797243421805),
                        contentDescription = strings.aiAssistantTitle,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = strings.aiAssistantTitle,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = strings.aiTagline,
                            style = MaterialTheme.typography.labelSmall,
                            color = GkcGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(
                        onClick = onToggleLanguage,
                        modifier = Modifier.testTag("ai_language_toggle")
                    ) {
                        Text(if (language == "hi") "EN" else "हिंदी", color = GkcGold)
                    }
                }

                // Controls & Actions Bar (accessible 48dp targets without crowding brand title)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isTeacherOrAdmin) {
                        IconButton(
                            onClick = onOpenAiControls,
                            modifier = Modifier.testTag("ai_controls_button")
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = "AI Controls", tint = GkcGold)
                        }
                    }
                    IconButton(
                        onClick = onToggleAutoVoiceReply,
                        modifier = Modifier.testTag("ai_auto_voice_toggle")
                    ) {
                        Icon(
                            imageVector = if (autoVoiceReply) Icons.Filled.VolumeUp else Icons.Filled.VolumeOff,
                            contentDescription = if (autoVoiceReply) "Disable auto voice replies" else "Enable auto voice replies",
                            tint = if (autoVoiceReply) GkcGold else Color.White.copy(alpha = 0.7f)
                        )
                    }
                    IconButton(
                        onClick = { showHistoryDialog = true },
                        modifier = Modifier.testTag("ai_history_button")
                    ) {
                        Icon(Icons.Filled.History, contentDescription = "History", tint = Color.White)
                    }
                    IconButton(
                        onClick = onNewChat,
                        modifier = Modifier.testTag("ai_new_chat_button")
                    ) {
                        Icon(Icons.Filled.AddComment, contentDescription = strings.newChat, tint = Color.White)
                    }
                    IconButton(
                        onClick = onClearChat,
                        modifier = Modifier.testTag("ai_clear_chat_button")
                    ) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = strings.clearChat, tint = Color.White)
                    }
                }

                // Active model + daily free-tier usage bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.18f))
                        .padding(horizontal = 14.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${aiConfig.activeModel} • ${account.className.ifBlank { "Class 10" }} (${account.board.ifBlank { "CBSE" }})",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = if (role == UserRole.ADMIN) "Admin Unlimited" else "Today: $usedCount/${aiConfig.dailyLimitPerUser}",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isQuotaReached) MaterialTheme.colorScheme.errorContainer else GkcGold
                    )
                }
            }
        }

        // Access / Offline / Quota Warning Banner
        val gateBanner: String? = when {
            !isOnline -> strings.offlineLabel
            !aiConfig.enabled -> "GKC AI TEACHER is currently paused by the Administrator."
            isStudentClassRestricted -> "GKC AI TEACHER is temporarily disabled for ${account.className} by your teacher."
            isQuotaReached -> "Daily limit (${aiConfig.dailyLimitPerUser}/day) reached. Review saved answers or retry tomorrow."
            else -> null
        }
        if (gateBanner != null) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = gateBanner,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("ai_gate_banner")
                )
            }
        }

        // Messages List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (sessionMessages.isEmpty() && chatUiState is AiChatUiState.Idle) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Namaste ${account.fullName.ifBlank { "Student" }}!",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(strings.aiGreeting, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(6.dp))
                            Text(
                                if (autoVoiceReply) "Auto Voice Replies: ON (Hindi & English)"
                                else "Personalized for ${account.className.ifBlank { "Class 10" }} (${account.board.ifBlank { "CBSE" }}). Powered by Google Gemini.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(Modifier.height(12.dp))
                            val starters = if (language == "hi") {
                                listOf(
                                    "द्विघात समीकरण हल करने के चरण समझाएँ",
                                    "प्रकाश संश्लेषण (Photosynthesis) सरल भाषा में",
                                    "${account.className.ifBlank { "कक्षा 10" }} विज्ञान महत्वपूर्ण प्रश्न"
                                )
                            } else {
                                listOf(
                                    "Solve x² - 5x + 6 = 0 step by step",
                                    "Explain Newton's Laws with daily examples",
                                    "Important Trigonometry formulas for ${account.className.ifBlank { "Class 10" }}"
                                )
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(starters) { prompt ->
                                    AssistChip(
                                        onClick = { onSendMessage(prompt) },
                                        enabled = !isInputLocked,
                                        label = { Text(prompt) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            items(sessionMessages, key = { it.id }) { msg ->
                val isUser = msg.sender == "user"
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        shape = RoundedCornerShape(
                            topStart = 16.dp,
                            topEnd = 16.dp,
                            bottomStart = if (isUser) 16.dp else 4.dp,
                            bottomEnd = if (isUser) 4.dp else 16.dp
                        ),
                        color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                        border = if (isUser) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        modifier = Modifier.widthIn(max = 336.dp)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            if (msg.attachmentLabel.isNotBlank()) {
                                Surface(
                                    color = if (isUser) Color.White.copy(alpha = 0.2f) else MaterialTheme.colorScheme.primaryContainer,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.padding(bottom = 6.dp)
                                ) {
                                    Text(
                                        text = "${msg.attachmentType}: ${msg.attachmentLabel}" +
                                            if (msg.attachmentSizeKb > 0) " (${msg.attachmentSizeKb} KB)" else "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isUser) Color.White else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            if (isUser) {
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White
                                )
                            } else {
                                FormattedAiResponseText(
                                    text = msg.text,
                                    textColor = MaterialTheme.colorScheme.onSurface
                                )
                                if (msg.modelUsed.isNotBlank()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = "Model: ${msg.modelUsed}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                // Assistant Actions: Listen / Pause / Resume / Stop, Copy, Regenerate
                                LazyRow(
                                    modifier = Modifier.padding(top = 4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    if (ttsReady) {
                                        val isThisActive = speakingMessageId == msg.id
                                        if (!isThisActive || ttsState == TtsPlaybackState.IDLE) {
                                            item {
                                                TextButton(
                                                    onClick = { startSpeakingMessage(msg) },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                    modifier = Modifier.testTag("ai_listen_${msg.id}")
                                                ) {
                                                    Icon(Icons.Filled.VolumeUp, contentDescription = strings.listen, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(strings.listen, style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        } else {
                                            item {
                                                TextButton(
                                                    onClick = {
                                                        if (ttsState == TtsPlaybackState.PLAYING) pauseSpeech() else resumeSpeech()
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                    modifier = Modifier.testTag("ai_pause_resume_${msg.id}")
                                                ) {
                                                    Icon(
                                                        imageVector = if (ttsState == TtsPlaybackState.PLAYING) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                                        contentDescription = if (ttsState == TtsPlaybackState.PLAYING) strings.pauseVoice else strings.resumeVoice,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        if (ttsState == TtsPlaybackState.PLAYING) strings.pauseVoice else strings.resumeVoice,
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                }
                                            }
                                            item {
                                                TextButton(
                                                    onClick = { stopSpeech() },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                                    modifier = Modifier.testTag("ai_stop_${msg.id}")
                                                ) {
                                                    Icon(Icons.Filled.Stop, contentDescription = strings.stopVoice, modifier = Modifier.size(16.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(strings.stopVoice, style = MaterialTheme.typography.labelSmall)
                                                }
                                            }
                                        }
                                    }
                                    item {
                                        TextButton(
                                            onClick = {
                                                clipboard.setText(AnnotatedString(msg.text))
                                                copiedMsgId = msg.id
                                            },
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                            modifier = Modifier.testTag("ai_copy_${msg.id}")
                                        ) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = strings.copyAnswer, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(
                                                if (copiedMsgId == msg.id) "Copied!" else strings.copyAnswer,
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    }
                                    item {
                                        TextButton(
                                            onClick = { onRegenerateMessage(msg.id) },
                                            enabled = !isInputLocked && chatUiState is AiChatUiState.Idle,
                                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                            modifier = Modifier.testTag("ai_regen_${msg.id}")
                                        ) {
                                            Icon(Icons.Filled.Refresh, contentDescription = strings.regenerateAnswer, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(strings.regenerateAnswer, style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (chatUiState is AiChatUiState.Loading) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("GKC AI TEACHER is thinking...", style = MaterialTheme.typography.bodySmall)
                    }
                }
            } else if (chatUiState is AiChatUiState.Streaming) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                        modifier = Modifier.widthIn(max = 336.dp)
                    ) {
                        FormattedAiResponseText(
                            text = chatUiState.partialReply,
                            textColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        // Error notice
        val activeError = (chatUiState as? AiChatUiState.Error)?.message ?: localError
        if (activeError != null) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = activeError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = {
                        localError = null
                        onDismissError()
                    }) {
                        Icon(Icons.Filled.Close, contentDescription = "Dismiss error")
                    }
                }
            }
        }

        // Live Dictation banner
        if (isDictating) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.RecordVoiceOver, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (language == "hi") "सुन रहा है... बोलने के बाद भेजने से पहले टेक्स्ट संपादित करें।" else "Listening... Speak now; edit text below before sending.",
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = stopDictation, modifier = Modifier.testTag("ai_stop_dictation_btn")) {
                        Text("Stop")
                    }
                }
            }
        }

        // Voice Note recording banner
        if (isRecordingAudio) {
            Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Filled.GraphicEq,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Recording voice question (${recordingSeconds}s / 45s)...",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = stopRecordingAndAttach,
                        modifier = Modifier.testTag("ai_stop_recording_button")
                    ) {
                        Text("Attach Audio")
                    }
                }
            }
        }

        // Pending attachment preview (Thumbnail / File Badge + Quick Action Chips)
        if (pendingAttachment != null) {
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        val bmp = pendingAttachment.bitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = pendingAttachment.label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                        } else {
                            Icon(
                                imageVector = if (pendingAttachment.attachmentType == "PDF") Icons.Filled.PictureAsPdf else Icons.Filled.AttachFile,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pendingAttachment.label,
                                style = MaterialTheme.typography.labelLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${pendingAttachment.attachmentType} • ${pendingAttachment.sizeKb} KB • Ready to send",
                                style = MaterialTheme.typography.labelSmall,
                                color = GkcTealSuccess
                            )
                        }
                        IconButton(onClick = onClearAttachment, modifier = Modifier.size(34.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Remove attachment", modifier = Modifier.size(18.dp))
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    val quickActions = when (pendingAttachment.attachmentType) {
                        "IMAGE" -> if (language == "hi") {
                            listOf("चरण-दर-चरण हल करें", "आरेख (Diagram) समझाएँ", "सरल हिंदी में समझाएँ")
                        } else {
                            listOf("Solve Step-by-Step", "Explain Diagram", "Explain in Simple Hindi")
                        }
                        "PDF", "DOCUMENT" -> if (language == "hi") {
                            listOf("अध्याय का सार लिखें", "मुख्य बिंदु समझाएँ", "रिवीजन नोट्स बनाएँ")
                        } else {
                            listOf("Summarize Chapter", "Explain Key Concepts", "Make Revision Notes", "Simple Hindi")
                        }
                        else -> emptyList()
                    }
                    if (quickActions.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(quickActions) { chipPrompt ->
                                AssistChip(
                                    onClick = {
                                        val finalPrompt = if (inputText.isBlank()) chipPrompt else "${inputText.trim()} — $chipPrompt"
                                        inputText = ""
                                        onSendMessage(finalPrompt)
                                    },
                                    label = { Text(chipPrompt, style = MaterialTheme.typography.labelSmall) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Composer Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            documentLauncher.launch(arrayOf("application/pdf", "text/plain"))
                        },
                        enabled = aiConfig.allowPdfInput && !isInputLocked,
                        modifier = Modifier.testTag("ai_attach_doc_button")
                    ) {
                        Icon(Icons.Filled.AttachFile, contentDescription = "Attach PDF or Document")
                    }
                    IconButton(
                        onClick = {
                            val hasPerm = ContextCompat.checkSelfPermission(
                                context, Manifest.permission.CAMERA
                            ) == PackageManager.PERMISSION_GRANTED
                            if (hasPerm) launchFullResCamera()
                            else cameraPermLauncher.launch(Manifest.permission.CAMERA)
                        },
                        enabled = aiConfig.allowImageInput && !isInputLocked,
                        modifier = Modifier.testTag("ai_camera_button")
                    ) {
                        Icon(Icons.Filled.CameraAlt, contentDescription = "Capture photo with camera")
                    }
                    IconButton(
                        onClick = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = aiConfig.allowImageInput && !isInputLocked,
                        modifier = Modifier.testTag("ai_gallery_button")
                    ) {
                        Icon(Icons.Filled.PhotoLibrary, contentDescription = "Pick image from gallery")
                    }
                    IconButton(
                        onClick = {
                            if (isDictating) {
                                stopDictation()
                            } else {
                                val hasAudioPerm = ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasAudioPerm) startDictation()
                                else {
                                    pendingAudioAction = "dictate"
                                    audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        enabled = !isInputLocked && !isRecordingAudio,
                        modifier = Modifier.testTag("ai_mic_button")
                    ) {
                        Icon(
                            Icons.Filled.RecordVoiceOver,
                            contentDescription = "Voice dictation",
                            tint = if (isDictating) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilterChip(
                        selected = isRecordingAudio,
                        onClick = {
                            if (isRecordingAudio) {
                                stopRecordingAndAttach()
                            } else {
                                val hasAudioPerm = ContextCompat.checkSelfPermission(
                                    context, Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (hasAudioPerm) startAudioRecording()
                                else {
                                    pendingAudioAction = "voicenote"
                                    audioPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            }
                        },
                        enabled = !isInputLocked && !isDictating,
                        leadingIcon = {
                            Icon(
                                imageVector = if (isRecordingAudio) Icons.Filled.Stop else Icons.Filled.Mic,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = {
                            Text(
                                if (isRecordingAudio) "Stop (${recordingSeconds}s)" else "Voice Note",
                                style = MaterialTheme.typography.labelSmall
                            )
                        },
                        modifier = Modifier.testTag("ai_voice_note_button")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = inputText,
                        onValueChange = { inputText = it },
                        placeholder = { Text(strings.askAnythingHint) },
                        maxLines = 3,
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("ai_prompt_input")
                    )
                    Spacer(Modifier.width(8.dp))
                    Surface(
                        shape = CircleShape,
                        color = if (!isInputLocked && !isRecordingAudio) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(48.dp)
                    ) {
                        IconButton(
                            onClick = {
                                if (isDictating) stopDictation()
                                val msg = inputText
                                inputText = ""
                                onSendMessage(msg)
                            },
                            enabled = !isInputLocked && !isRecordingAudio && chatUiState !is AiChatUiState.Loading && chatUiState !is AiChatUiState.Streaming,
                            modifier = Modifier.testTag("ai_send_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send",
                                tint = Color.White
                            )
                        }
                    }
                }
            }
        }
    }

    if (showHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showHistoryDialog = false },
            title = { Text("Conversation History") },
            text = {
                if (savedConversations.isEmpty()) {
                    Text("No saved conversations yet.")
                } else {
                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(savedConversations, key = { it.conversationId.ifBlank { it.id } }) { conv ->
                            val sid = conv.conversationId.ifBlank { conv.id }
                            Card(
                                onClick = {
                                    onSelectSession(sid)
                                    showHistoryDialog = false
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = conv.title.ifBlank { "Learning Session" },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography.titleSmall
                                        )
                                        if (conv.lastMessagePreview.isNotBlank()) {
                                            Text(
                                                text = conv.lastMessagePreview,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            text = "${conv.className.ifBlank { "All" }} • ${conv.messageCount} msgs",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(onClick = { onDeleteSession(sid) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete conversation")
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showHistoryDialog = false }) { Text("Close") }
            }
        )
    }
}

private fun decodeSampledBitmap(context: android.content.Context, uri: Uri, maxDim: Int): Bitmap? =
    runCatching {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOpts)
        }
        val rawW = boundsOpts.outWidth
        val rawH = boundsOpts.outHeight
        var sampleSize = 1
        if (rawW > maxDim || rawH > maxDim) {
            val halfW = rawW / 2
            val halfH = rawH / 2
            while ((halfW / sampleSize) >= maxDim && (halfH / sampleSize) >= maxDim) {
                sampleSize *= 2
            }
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        }
    }.getOrNull()
