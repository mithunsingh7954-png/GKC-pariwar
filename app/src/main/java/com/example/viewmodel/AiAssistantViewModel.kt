package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiAssistantRepository
import com.example.data.AiConfig
import com.example.data.AiConversation
import com.example.data.AiMessage
import com.example.data.AiUsage
import com.example.data.CoachingCatalog
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

sealed interface AiChatUiState {
    data object Idle : AiChatUiState
    data object Loading : AiChatUiState
    data class Streaming(val partialReply: String) : AiChatUiState
    data class Error(val message: String) : AiChatUiState
}

data class PendingAttachment(
    val label: String,
    val attachmentType: String,
    val sizeKb: Long,
    val bitmap: Bitmap? = null,
    val documentBytes: ByteArray? = null,
    val mimeType: String? = null
)

data class StudentAiProfileContext(
    val fullName: String = "Learner",
    val role: String = "student",
    val className: String = "Class 10",
    val board: String = "CBSE",
    val preferredLanguage: String = "en"
)

data class AiStreamTurn(
    val sender: String,
    val text: String
)

interface GeminiTeacherClient {
    fun streamResponse(
        modelName: String,
        systemInstructionText: String,
        history: List<AiStreamTurn>,
        userPrompt: String,
        imageBitmap: Bitmap?,
        inlineBytes: ByteArray?,
        inlineMimeType: String?
    ): Flow<String>
}

class FirebaseGeminiTeacherClient : GeminiTeacherClient {
    override fun streamResponse(
        modelName: String,
        systemInstructionText: String,
        history: List<AiStreamTurn>,
        userPrompt: String,
        imageBitmap: Bitmap?,
        inlineBytes: ByteArray?,
        inlineMimeType: String?
    ): Flow<String> = flow {
        val level = when (modelName) {
            // gemini-4-hydrogen and gemini-3.8-flash must NOT use ThinkingLevel.MINIMAL (HTTP 400).
            "gemini-4-hydrogen", "gemini-3.8-flash" -> ThinkingLevel.LOW
            else -> ThinkingLevel.MINIMAL
        }
        val model = Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content { text(systemInstructionText) }
        )

        if (imageBitmap != null || (inlineBytes != null && !inlineMimeType.isNullOrBlank())) {
            val multimodalPrompt = content {
                imageBitmap?.let { image(it) }
                if (inlineBytes != null && !inlineMimeType.isNullOrBlank()) {
                    inlineData(inlineBytes, inlineMimeType)
                }
                text(userPrompt)
            }
            model.generateContentStream(multimodalPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) emit(delta)
            }
        } else {
            val historyContent: List<Content> = history.map { msg ->
                content(role = if (msg.sender == "assistant") "model" else "user") {
                    text(msg.text)
                }
            }
            val chat = model.startChat(history = historyContent)
            chat.sendMessageStream(userPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) emit(delta)
            }
        }
    }
}

class AiAssistantViewModel(
    private val repository: AiAssistantRepository,
    private val currentUserId: String,
    private val networkChecker: () -> Boolean = { true },
    private val geminiClient: GeminiTeacherClient = FirebaseGeminiTeacherClient(),
    private val dateKeyProvider: () -> String = {
        LocalDate.now(ZoneId.of("Asia/Kolkata")).toString()
    }
) : ViewModel() {

    private val todayKey: String = dateKeyProvider()

    private val _chatUiState = MutableStateFlow<AiChatUiState>(AiChatUiState.Idle)
    val chatUiState: StateFlow<AiChatUiState> = _chatUiState.asStateFlow()

    private val _currentSessionId = MutableStateFlow(UUID.randomUUID().toString().take(12))
    val currentSessionId: StateFlow<String> = _currentSessionId.asStateFlow()

    private val _pendingAttachment = MutableStateFlow<PendingAttachment?>(null)
    val pendingAttachment: StateFlow<PendingAttachment?> = _pendingAttachment.asStateFlow()

    private val _userContext = MutableStateFlow(StudentAiProfileContext())
    val userContext: StateFlow<StudentAiProfileContext> = _userContext.asStateFlow()

    val aiConfigState: StateFlow<AiConfig> = repository.observeAiConfig()
        .catch { error ->
            if (error is CancellationException) throw error
            Log.w(TAG, "AI config stream failed; using defaults", error)
            emit(AiConfig())
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AiConfig())

    val myAiUsageTodayState: StateFlow<AiUsage?> =
        if (currentUserId.isBlank()) {
            MutableStateFlow(null)
        } else {
            repository.observeMyAiUsageToday(currentUserId, todayKey)
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "AI usage stream failed", error)
                    emit(null)
                }
                .stateIn(viewModelScope, SharingStarted.Eagerly, null)
        }

    val conversationsState: StateFlow<UiState<List<AiConversation>>> =
        if (currentUserId.isBlank()) {
            MutableStateFlow(UiState.Error("Authentication required to view AI chat history."))
        } else {
            repository.observeAiConversations(currentUserId)
                .map<List<AiConversation>, UiState<List<AiConversation>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val root = firestoreError ?: error
                    Log.w(TAG, "AI conversations stream failed", root)
                    emit(UiState.Error(root.localizedMessage ?: "Failed to load chat sessions"))
                }
                .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Loading)
        }

    val messagesState: StateFlow<UiState<List<AiMessage>>> =
        if (currentUserId.isBlank()) {
            MutableStateFlow(UiState.Error("Authentication required to view AI messages."))
        } else {
            repository.observeAiMessages(currentUserId)
                .map<List<AiMessage>, UiState<List<AiMessage>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val root = firestoreError ?: error
                    Log.w(TAG, "AI messages stream failed", root)
                    emit(UiState.Error(root.localizedMessage ?: "Failed to load messages"))
                }
                .stateIn(viewModelScope, SharingStarted.Eagerly, UiState.Loading)
        }

    fun updateUserContext(
        fullName: String,
        role: String,
        className: String,
        board: String,
        preferredLanguage: String
    ) {
        _userContext.value = StudentAiProfileContext(
            fullName = fullName.ifBlank { "Learner" },
            role = role.ifBlank { "student" },
            className = className.ifBlank { "Class 10" },
            board = board.ifBlank { "CBSE" },
            preferredLanguage = if (preferredLanguage == "hi") "hi" else "en"
        )
    }

    internal fun buildSystemInstruction(ctx: StudentAiProfileContext, responseLanguage: String): String {
        val boardLabel = if (ctx.board.equals("BSEB", ignoreCase = true)) {
            "Bihar Board (BSEB)"
        } else {
            "CBSE (NCERT)"
        }
        val roleLine = if (ctx.role.equals("teacher", ignoreCase = true) || ctx.role.equals("admin", ignoreCase = true)) {
            "You are assisting a faculty member (${ctx.fullName}) with lesson prep, examples, and student explanations."
        } else {
            "Student profile: Name=${ctx.fullName}, Class=${ctx.className}, Board=$boardLabel."
        }
        val langNote = if (responseLanguage == "hi") {
            "Default response language: Clear Hindi (Devanagari), keeping standard scientific/mathematical symbols and key terms clear."
        } else {
            "Default response language: Clear, simple Indian school English. Provide brief Hindi meaning in brackets when explaining difficult vocabulary."
        }
        return """
            You are GKC AI TEACHER ("Your Personal Digital Learning Assistant."), the official AI tutor for ${CoachingCatalog.INSTITUTE_NAME} (${CoachingCatalog.APP_BRAND}), Begusarai, Bihar.
            $roleLine
            $langNote
            Pedagogical Rules:
            1. Teach Classes 1 to 12 students patiently and step-by-step using clear headings, numbered steps, and formulas.
            2. Match depth, examples, and syllabus alignment to ${ctx.className} ($boardLabel).
            3. Never invent facts, fake citations, or pretend to read unreadable/blurry images or empty files—if an image or PDF is unclear, honestly ask the user for a clearer crop or page.
            4. End complex answers with a quick 1-line summary or practice check question when helpful.
        """.trimIndent()
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        val message = e.message.orEmpty().lowercase()
        if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
            return false
        }
        return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
            TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
    }

    private suspend fun streamWithFallback(
        config: AiConfig,
        systemInstructionText: String,
        history: List<AiStreamTurn>,
        prompt: String,
        attachment: PendingAttachment?
    ): Pair<String, String> {
        val primaryName = config.activeModel.ifBlank { "gemini-4-hydrogen" }
        val fallbackName = config.fallbackModel.ifBlank { "gemini-3.5-flash-lite" }

        suspend fun collectStream(modelName: String, timeoutMs: Long): String =
            withTimeout(timeoutMs) {
                val buffer = StringBuilder()
                geminiClient.streamResponse(
                    modelName = modelName,
                    systemInstructionText = systemInstructionText,
                    history = history,
                    userPrompt = prompt,
                    imageBitmap = attachment?.bitmap,
                    inlineBytes = attachment?.documentBytes,
                    inlineMimeType = attachment?.mimeType
                ).collect { delta ->
                    if (delta.isNotEmpty()) {
                        buffer.append(delta)
                        _chatUiState.value = AiChatUiState.Streaming(buffer.toString())
                    }
                }
                buffer.toString()
            }

        return try {
            val reply = collectStream(primaryName, PRIMARY_TIMEOUT_MS)
            reply to primaryName
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model $primaryName timed out; falling back to $fallbackName", e)
            if (fallbackName == primaryName) throw e
            val reply = collectStream(fallbackName, FALLBACK_TIMEOUT_MS)
            reply to fallbackName
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e) || fallbackName == primaryName) throw e
            Log.w(TAG, "Primary model $primaryName hit transient error; falling back to $fallbackName", e)
            val reply = collectStream(fallbackName, FALLBACK_TIMEOUT_MS)
            reply to fallbackName
        }
    }

    fun attachImage(label: String, bitmap: Bitmap) {
        val config = aiConfigState.value
        if (!config.allowImageInput) {
            _chatUiState.value = AiChatUiState.Error("Image questions are currently disabled by the Administrator.")
            return
        }
        val scaled = scaleBitmapIfNeeded(bitmap, MAX_IMAGE_DIMENSION_PX)
        val estimatedKb = estimateJpegKb(scaled)
        if (estimatedKb > MAX_IMAGE_KB) {
            _chatUiState.value = AiChatUiState.Error("Compressed image exceeds 2 MB limit. Please crop or pick a smaller photo.")
            return
        }
        _pendingAttachment.value = PendingAttachment(
            label = label,
            attachmentType = "IMAGE",
            sizeKb = estimatedKb.coerceAtLeast(1L),
            bitmap = scaled,
            mimeType = "image/jpeg"
        )
        dismissError()
    }

    fun attachDocument(label: String, bytes: ByteArray, mimeType: String) {
        val config = aiConfigState.value
        if (!config.allowPdfInput) {
            _chatUiState.value = AiChatUiState.Error("PDF & document analysis is currently disabled by the Administrator.")
            return
        }
        val cleanMime = mimeType.lowercase().substringBefore(";").trim()
        if (cleanMime !in ALLOWED_DOC_MIMES && !cleanMime.startsWith("text/")) {
            _chatUiState.value = AiChatUiState.Error(
                "Unsupported document format ($cleanMime). Please choose a PDF or plain text (.txt) file."
            )
            return
        }
        if (bytes.isEmpty()) {
            _chatUiState.value = AiChatUiState.Error("Selected file is empty.")
            return
        }
        if (bytes.size > MAX_PDF_BYTES) {
            _chatUiState.value = AiChatUiState.Error(
                "Document exceeds the 10 MB limit. Please select a smaller PDF or split chapters."
            )
            return
        }
        val attachType = if (cleanMime == "application/pdf") "PDF" else "DOCUMENT"
        _pendingAttachment.value = PendingAttachment(
            label = label,
            attachmentType = attachType,
            sizeKb = (bytes.size / 1024L).coerceAtLeast(1L),
            documentBytes = bytes,
            mimeType = cleanMime
        )
        dismissError()
    }

    fun attachAudio(label: String, bytes: ByteArray, mimeType: String = "audio/mp4") {
        if (bytes.size > MAX_PDF_BYTES) {
            _chatUiState.value = AiChatUiState.Error(
                "Voice note exceeds 10 MB limit. Keep voice questions under 45 seconds."
            )
            return
        }
        _pendingAttachment.value = PendingAttachment(
            label = label,
            attachmentType = "AUDIO",
            sizeKb = (bytes.size / 1024L).coerceAtLeast(1L),
            documentBytes = bytes,
            mimeType = mimeType
        )
        dismissError()
    }

    fun clearAttachment() {
        _pendingAttachment.value = null
    }

    fun startNewChat() {
        _currentSessionId.value = UUID.randomUUID().toString().take(12)
        _chatUiState.value = AiChatUiState.Idle
        _pendingAttachment.value = null
    }

    fun selectSession(sessionId: String) {
        _currentSessionId.value = sessionId
        _chatUiState.value = AiChatUiState.Idle
    }

    fun deleteConversation(conversationId: String) {
        if (currentUserId.isBlank()) return
        viewModelScope.launch {
            repository.deleteAiConversation(currentUserId, conversationId)
            if (_currentSessionId.value == conversationId) {
                startNewChat()
            }
        }
    }

    fun clearCurrentChat() {
        if (currentUserId.isBlank()) return
        val sid = _currentSessionId.value
        viewModelScope.launch {
            repository.deleteAiConversation(currentUserId, sid)
            _currentSessionId.value = UUID.randomUUID().toString().take(12)
            _chatUiState.value = AiChatUiState.Idle
            _pendingAttachment.value = null
        }
    }

    fun dismissError() {
        if (_chatUiState.value is AiChatUiState.Error) {
            _chatUiState.value = AiChatUiState.Idle
        }
    }

    fun setLocalError(message: String) {
        _chatUiState.value = AiChatUiState.Error(message)
    }

    private fun checkAccessAndQuota(): String? {
        if (currentUserId.isBlank()) {
            return "Please sign in with Google to use GKC AI TEACHER."
        }
        if (!networkChecker()) {
            return "No internet connection. Please connect to Wi-Fi or mobile data and try again."
        }
        val config = aiConfigState.value
        if (!config.enabled) {
            return "GKC AI TEACHER is temporarily disabled by the Administrator."
        }
        val ctx = _userContext.value
        if (ctx.role.equals("student", ignoreCase = true) &&
            config.disabledClasses.any { it.equals(ctx.className, ignoreCase = true) }
        ) {
            return "GKC AI TEACHER is currently paused for ${ctx.className} by your teacher."
        }
        val usedToday = myAiUsageTodayState.value?.requestCount ?: 0L
        val isAdmin = ctx.role.equals("admin", ignoreCase = true)
        if (!isAdmin && usedToday >= config.dailyLimitPerUser) {
            return "Daily AI limit (${config.dailyLimitPerUser} questions/day) reached for today. You can still review saved chats or try again tomorrow."
        }
        return null
    }

    fun sendMessage(userText: String, language: String) {
        if (_chatUiState.value is AiChatUiState.Loading || _chatUiState.value is AiChatUiState.Streaming) {
            return
        }
        val trimmed = userText.trim()
        val attachment = _pendingAttachment.value
        if (trimmed.isEmpty() && attachment == null) return

        val gateError = checkAccessAndQuota()
        if (gateError != null) {
            _chatUiState.value = AiChatUiState.Error(gateError)
            return
        }

        val isAudioAttachment = attachment?.attachmentType == "AUDIO"
        val promptText = trimmed.ifEmpty {
            when {
                isAudioAttachment && language == "hi" ->
                    "कृपया इस आवाज़ (ऑडियो) प्रश्न को सुनें और स्पष्ट शैक्षिक उत्तर हिंदी में दें।"
                isAudioAttachment ->
                    "Please listen to this student's audio question carefully and give a clear, step-by-step educational answer."
                attachment?.attachmentType == "PDF" && language == "hi" ->
                    "कृपया इस संलग्न PDF दस्तावेज़ का सार और मुख्य बिंदु सरल हिंदी में समझाएँ।"
                attachment?.attachmentType == "PDF" ->
                    "Please summarize and explain this attached PDF study document clearly."
                language == "hi" ->
                    "कृपया इस संलग्न अध्ययन सामग्री का विश्लेषण करें और चरण-दर-चरण समझाएँ।"
                else ->
                    "Please analyze and explain this attached study material step by step."
            }
        }

        val sessionId = _currentSessionId.value
        val existingMessages = (messagesState.value as? UiState.Success)?.data
            ?.filter { it.conversationId == sessionId }
            .orEmpty()

        viewModelScope.launch {
            _chatUiState.value = AiChatUiState.Loading
            _pendingAttachment.value = null

            val ctx = _userContext.value
            val config = aiConfigState.value
            val sessionTitle = existingMessages.firstOrNull()?.text?.take(48)
                ?: promptText.take(48).ifBlank { attachment?.label ?: "New Session" }

            repository.upsertAiConversation(
                conversationId = sessionId,
                title = sessionTitle,
                className = ctx.className,
                board = ctx.board,
                language = language,
                messageCount = existingMessages.size + 1L,
                lastMessagePreview = promptText.take(120)
            )
            repository.saveAiMessage(
                conversationId = sessionId,
                sender = "user",
                text = promptText,
                language = language,
                attachmentLabel = attachment?.label.orEmpty(),
                attachmentType = attachment?.attachmentType ?: "NONE",
                attachmentSizeKb = attachment?.sizeKb ?: 0L,
                status = "COMPLETED"
            )

            generateAndPersistReply(
                config = config,
                ctx = ctx,
                sessionId = sessionId,
                sessionTitle = sessionTitle,
                historyMessages = existingMessages,
                promptText = promptText,
                language = language,
                attachment = attachment,
                existingAssistantMsgIdToUpdate = null
            )
        }
    }

    fun regenerateLastResponse(language: String, targetAssistantMessageId: String? = null) {
        if (_chatUiState.value is AiChatUiState.Loading || _chatUiState.value is AiChatUiState.Streaming) {
            return
        }
        val gateError = checkAccessAndQuota()
        if (gateError != null) {
            _chatUiState.value = AiChatUiState.Error(gateError)
            return
        }

        val sessionId = _currentSessionId.value
        val sessionMsgs = (messagesState.value as? UiState.Success)?.data
            ?.filter { it.conversationId == sessionId }
            .orEmpty()
        if (sessionMsgs.isEmpty()) return

        val lastUserMsg = if (targetAssistantMessageId != null) {
            val targetIdx = sessionMsgs.indexOfFirst { it.id == targetAssistantMessageId }
            if (targetIdx > 0) {
                sessionMsgs.subList(0, targetIdx).lastOrNull { it.sender == "user" }
            } else {
                sessionMsgs.lastOrNull { it.sender == "user" }
            }
        } else {
            sessionMsgs.lastOrNull { it.sender == "user" }
        } ?: return

        val historyBeforePrompt = sessionMsgs.takeWhile { it.id != lastUserMsg.id }
        val existingAssistant = sessionMsgs.dropWhile { it.id != lastUserMsg.id }
            .drop(1)
            .firstOrNull { it.sender == "assistant" }

        viewModelScope.launch {
            _chatUiState.value = AiChatUiState.Loading
            val ctx = _userContext.value
            val config = aiConfigState.value
            val sessionTitle = sessionMsgs.firstOrNull()?.text?.take(48) ?: "Learning Session"

            generateAndPersistReply(
                config = config,
                ctx = ctx,
                sessionId = sessionId,
                sessionTitle = sessionTitle,
                historyMessages = historyBeforePrompt,
                promptText = lastUserMsg.text,
                language = language,
                attachment = null,
                existingAssistantMsgIdToUpdate = existingAssistant?.id
            )
        }
    }

    private suspend fun generateAndPersistReply(
        config: AiConfig,
        ctx: StudentAiProfileContext,
        sessionId: String,
        sessionTitle: String,
        historyMessages: List<AiMessage>,
        promptText: String,
        language: String,
        attachment: PendingAttachment?,
        existingAssistantMsgIdToUpdate: String?
    ) {
        try {
            val languageDirective = if (language == "hi") {
                "\n\n[Respond clearly in Hindi (Devanagari) with clean headings, steps, and helpful school-level examples.]"
            } else {
                "\n\n[Respond clearly in English with clean headings, steps, and helpful school-level examples.]"
            }
            val sysInstruction = buildSystemInstruction(ctx, language)
            val historyTurns = historyMessages.takeLast(12).map { msg ->
                AiStreamTurn(sender = msg.sender, text = msg.text)
            }

            val (replyText, modelUsed) = streamWithFallback(
                config = config,
                systemInstructionText = sysInstruction,
                history = historyTurns,
                prompt = promptText + languageDirective,
                attachment = attachment
            )

            val cleanedReply = replyText.trim()
            if (cleanedReply.isNotEmpty()) {
                if (!existingAssistantMsgIdToUpdate.isNullOrBlank()) {
                    repository.updateAiMessage(
                        messageId = existingAssistantMsgIdToUpdate,
                        text = cleanedReply,
                        status = "COMPLETED",
                        modelUsed = modelUsed
                    )
                } else {
                    repository.saveAiMessage(
                        conversationId = sessionId,
                        sender = "assistant",
                        text = cleanedReply,
                        language = language,
                        modelUsed = modelUsed,
                        status = "COMPLETED"
                    )
                }
                repository.upsertAiConversation(
                    conversationId = sessionId,
                    title = sessionTitle,
                    className = ctx.className,
                    board = ctx.board,
                    language = language,
                    messageCount = (historyMessages.size + 2L),
                    lastMessagePreview = cleanedReply.take(140)
                )
                repository.recordAiUsage(
                    dateKey = todayKey,
                    userName = ctx.fullName,
                    className = ctx.className,
                    board = ctx.board,
                    hasAttachment = attachment != null,
                    modelUsed = modelUsed
                )
                _chatUiState.value = AiChatUiState.Idle
            } else {
                _chatUiState.value = AiChatUiState.Error("GKC AI TEACHER returned an empty response. Please try again.")
            }
        } catch (e: QuotaExceededException) {
            Log.w(TAG, "Free-tier Gemini quota/rate limit reached", e)
            _chatUiState.value = AiChatUiState.Error(
                "Free-tier Gemini quota is temporarily busy. Please wait a few seconds and retry."
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI streaming timed out after fallback attempt", e)
            _chatUiState.value = AiChatUiState.Error(
                "Response timed out. Please check your internet connection and retry."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "GKC AI generation failed", e)
            val msg = e.localizedMessage.orEmpty()
            val friendly = when {
                !networkChecker() -> "Internet connection lost while waiting for GKC AI TEACHER."
                TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ->
                    "Free-tier Gemini rate limit reached temporarily. Please wait a few seconds and retry."
                "quota" in msg.lowercase() || "rate limit" in msg.lowercase() ->
                    "Gemini free-tier quota limit reached temporarily. Please try again shortly."
                else -> msg.ifBlank { "GKC AI TEACHER could not answer right now. Please try again." }
            }
            _chatUiState.value = AiChatUiState.Error(friendly)
        }
    }

    private fun scaleBitmapIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxDim && h <= maxDim) return bitmap
        val ratio = if (w >= h) maxDim.toFloat() / w else maxDim.toFloat() / h
        val targetW = (w * ratio).toInt().coerceAtLeast(1)
        val targetH = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
    }

    private fun estimateJpegKb(bitmap: Bitmap): Long {
        return runCatching {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
            (out.size() / 1024L)
        }.getOrDefault(128L)
    }

    companion object {
        private const val TAG = "GkcAiTeacherVM"
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L
        private const val MAX_IMAGE_DIMENSION_PX = 1280
        private const val MAX_IMAGE_KB = 2048L
        const val MAX_PDF_BYTES = 10 * 1024 * 1024
        private val ALLOWED_DOC_MIMES = setOf(
            "application/pdf",
            "text/plain",
            "text/markdown",
            "text/csv",
            "application/msword",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
        )
        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable", "overloaded", "high demand", "resource exhausted",
            "resource_exhausted", "quota", "rate limit", "too many requests", "deadline exceeded"
        )
    }
}
