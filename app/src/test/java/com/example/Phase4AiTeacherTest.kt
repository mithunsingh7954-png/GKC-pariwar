package com.example

import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.example.data.AiAssistantRepository
import com.example.data.AiConfig
import com.example.data.AiConversation
import com.example.data.AiMessage
import com.example.data.AiUsage
import com.example.data.UserAccount
import com.example.ui.i18n.EnglishStrings
import com.example.ui.i18n.HindiStrings
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.splitForTtsChunks
import com.example.ui.theme.GkcPariwarTheme
import com.example.viewmodel.AiAssistantViewModel
import com.example.viewmodel.AiChatUiState
import com.example.viewmodel.AiStreamTurn
import com.example.viewmodel.GeminiTeacherClient
import com.example.viewmodel.UiState
import com.google.firebase.ai.type.QuotaExceededException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

private class FakeAiRepository : AiAssistantRepository {
    val configFlow = MutableStateFlow(AiConfig())
    val usageFlow = MutableStateFlow<AiUsage?>(null)
    val conversationsFlow = MutableStateFlow<List<AiConversation>>(emptyList())
    val messagesFlow = MutableStateFlow<List<AiMessage>>(emptyList())

    override fun observeAiConfig(): Flow<AiConfig> = configFlow
    override fun observeMyAiUsageToday(uid: String, dateKey: String): Flow<AiUsage?> = usageFlow
    override fun observeAiConversations(uid: String): Flow<List<AiConversation>> = conversationsFlow
    override fun observeAiMessages(uid: String): Flow<List<AiMessage>> = messagesFlow

    override suspend fun upsertAiConversation(
        conversationId: String,
        title: String,
        className: String,
        board: String,
        language: String,
        messageCount: Long,
        lastMessagePreview: String
    ): Result<Unit> {
        val list = conversationsFlow.value.toMutableList()
        val idx = list.indexOfFirst { it.conversationId == conversationId }
        val conv = AiConversation(
            id = conversationId,
            conversationId = conversationId,
            userId = "test_student",
            title = title,
            className = className,
            board = board,
            language = language,
            messageCount = messageCount,
            lastMessagePreview = lastMessagePreview
        )
        if (idx >= 0) list[idx] = conv else list.add(0, conv)
        conversationsFlow.value = list
        return Result.success(Unit)
    }

    override suspend fun saveAiMessage(
        conversationId: String,
        sender: String,
        text: String,
        language: String,
        attachmentLabel: String,
        attachmentType: String,
        attachmentSizeKb: Long,
        modelUsed: String,
        status: String,
        messageId: String?
    ): Result<String> {
        val id = messageId ?: UUID.randomUUID().toString().take(10)
        val msg = AiMessage(
            id = id,
            conversationId = conversationId,
            userId = "test_student",
            sender = sender,
            text = text,
            attachmentLabel = attachmentLabel,
            attachmentType = attachmentType,
            attachmentSizeKb = attachmentSizeKb,
            language = language,
            modelUsed = modelUsed,
            status = status
        )
        messagesFlow.value = messagesFlow.value + msg
        return Result.success(id)
    }

    override suspend fun updateAiMessage(
        messageId: String,
        text: String,
        status: String,
        modelUsed: String
    ): Result<Unit> {
        messagesFlow.value = messagesFlow.value.map { m ->
            if (m.id == messageId) m.copy(text = text, status = status, modelUsed = modelUsed) else m
        }
        return Result.success(Unit)
    }

    override suspend fun recordAiUsage(
        dateKey: String,
        userName: String,
        className: String,
        board: String,
        hasAttachment: Boolean,
        modelUsed: String
    ): Result<AiUsage> {
        val existing = usageFlow.value
        val updated = AiUsage(
            id = "test_student_$dateKey",
            userId = "test_student",
            userName = userName,
            className = className,
            board = board,
            dateKey = dateKey,
            requestCount = (existing?.requestCount ?: 0L) + 1L,
            attachmentCount = (existing?.attachmentCount ?: 0L) + if (hasAttachment) 1L else 0L,
            lastModelUsed = modelUsed
        )
        usageFlow.value = updated
        return Result.success(updated)
    }

    override suspend fun deleteAiConversation(uid: String, conversationId: String): Result<Unit> {
        conversationsFlow.value = conversationsFlow.value.filterNot { it.conversationId == conversationId }
        messagesFlow.value = messagesFlow.value.filterNot { it.conversationId == conversationId }
        return Result.success(Unit)
    }

    override suspend fun clearAllAiConversations(uid: String): Result<Unit> {
        conversationsFlow.value = emptyList()
        messagesFlow.value = emptyList()
        return Result.success(Unit)
    }
}

private class FakeGeminiTeacherClient : GeminiTeacherClient {
    var lastModelCalled: String? = null
    var lastSystemInstruction: String? = null
    var lastPrompt: String? = null
    var lastHistory: List<AiStreamTurn> = emptyList()
    var lastBitmap: Bitmap? = null
    var lastInlineBytes: ByteArray? = null
    var lastInlineMime: String? = null
    var failPrimaryWithQuota: Boolean = false
    var failAllWithQuota: Boolean = false
    var replyText: String = "## Step 1\nSolve **x² - 5x + 6 = 0**\n1. (x - 2)(x - 3) = 0\n2. x = 2 or x = 3"

    override fun streamResponse(
        modelName: String,
        systemInstructionText: String,
        history: List<AiStreamTurn>,
        userPrompt: String,
        imageBitmap: Bitmap?,
        inlineBytes: ByteArray?,
        inlineMimeType: String?
    ): Flow<String> = flow {
        lastModelCalled = modelName
        lastSystemInstruction = systemInstructionText
        lastPrompt = userPrompt
        lastHistory = history
        lastBitmap = imageBitmap
        lastInlineBytes = inlineBytes
        lastInlineMime = inlineMimeType

        if (failAllWithQuota || (failPrimaryWithQuota && modelName == "gemini-4-hydrogen")) {
            throw RuntimeException("HTTP 429 quota rate limit exceeded")
        }
        emit(replyText)
    }
}

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase4AiTeacherTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun scenario_1_3_english_text_qa_and_personalized_context() = runTest {
        val repo = FakeAiRepository()
        val client = FakeGeminiTeacherClient()
        val vm = AiAssistantViewModel(repo, "test_student", { true }, client) { "2026-12-15" }
        vm.updateUserContext("Rohit Kumar", "student", "Class 10", "CBSE", "en")

        vm.sendMessage("Explain Pythagoras theorem", "en")
        advanceUntilIdle()

        assertTrue(client.lastSystemInstruction.orEmpty().contains("GKC AI TEACHER"))
        assertTrue(client.lastSystemInstruction.orEmpty().contains("Class 10"))
        assertTrue(client.lastSystemInstruction.orEmpty().contains("CBSE"))
        assertTrue(client.lastSystemInstruction.orEmpty().contains("Rohit Kumar"))
        assertEquals(2, repo.messagesFlow.value.size)
        assertEquals("assistant", repo.messagesFlow.value.last().sender)
        assertEquals(1L, repo.usageFlow.value?.requestCount)
        assertEquals(AiChatUiState.Idle, vm.chatUiState.value)
    }

    @Test
    fun scenario_2_hindi_response_and_tts_chunking() = runTest {
        val repo = FakeAiRepository()
        val client = FakeGeminiTeacherClient().apply {
            replyText = "# प्रकाश संश्लेषण\n**पौधे** सूर्य के प्रकाश में भोजन बनाते हैं। यह प्रक्रिया हरितलवक में होती है।"
        }
        val vm = AiAssistantViewModel(repo, "test_student", { true }, client) { "2026-12-15" }
        vm.updateUserContext("Ananya", "student", "Class 12", "BSEB", "hi")

        vm.sendMessage("प्रकाश संश्लेषण क्या है?", "hi")
        advanceUntilIdle()

        assertTrue(client.lastPrompt.orEmpty().contains("Hindi (Devanagari)"))
        assertEquals("hi", repo.messagesFlow.value.last().language)
        val chunks = splitForTtsChunks(repo.messagesFlow.value.last().text)
        assertTrue(chunks.isNotEmpty())
        assertTrue(chunks.first().contains("प्रकाश संश्लेषण"))
    }

    @Test
    fun scenario_4_image_scaling_and_multimodal_upload() = runTest {
        val repo = FakeAiRepository()
        val client = FakeGeminiTeacherClient()
        val vm = AiAssistantViewModel(repo, "test_student", { true }, client) { "2026-12-15" }

        val oversizedBmp = Bitmap.createBitmap(2560, 1920, Bitmap.Config.ARGB_8888)
        vm.attachImage("Homework Page", oversizedBmp)
        val pending = vm.pendingAttachment.value
        assertNotNull(pending)
        assertEquals("IMAGE", pending?.attachmentType)
        assertTrue((pending?.bitmap?.width ?: 9999) <= 1280)

        vm.sendMessage("Solve Q3 from photo", "en")
        advanceUntilIdle()

        assertNotNull(client.lastBitmap)
        assertEquals("IMAGE", repo.messagesFlow.value.first().attachmentType)
        assertEquals(1L, repo.usageFlow.value?.attachmentCount)
    }

    @Test
    fun scenario_5_pdf_validation_size_limit_and_analysis() = runTest {
        val repo = FakeAiRepository()
        val client = FakeGeminiTeacherClient()
        val vm = AiAssistantViewModel(repo, "test_student", { true }, client) { "2026-12-15" }

        // Reject unsupported format
        vm.attachDocument("virus.exe", byteArrayOf(1, 2, 3), "application/octet-stream")
        assertTrue(vm.chatUiState.value is AiChatUiState.Error)
        assertNull(vm.pendingAttachment.value)

        // Reject > 10 MB PDF
        val tooBig = ByteArray(AiAssistantViewModel.MAX_PDF_BYTES + 10)
        vm.attachDocument("huge.pdf", tooBig, "application/pdf")
        assertTrue(vm.chatUiState.value is AiChatUiState.Error)

        // Accept valid PDF
        val pdfBytes = "%PDF-1.4\nChapter 1 Light Notes".toByteArray()
        vm.attachDocument("light_notes.pdf", pdfBytes, "application/pdf")
        assertEquals("PDF", vm.pendingAttachment.value?.attachmentType)

        vm.sendMessage("", "en")
        advanceUntilIdle()

        assertNotNull(client.lastInlineBytes)
        assertEquals("application/pdf", client.lastInlineMime)
        assertTrue(client.lastPrompt.orEmpty().contains("summarize", ignoreCase = true))
    }

    @Test
    fun scenario_8_9_chat_history_new_chat_clear_and_regenerate() = runTest {
        val repo = FakeAiRepository()
        val client = FakeGeminiTeacherClient()
        val vm = AiAssistantViewModel(repo, "test_student", { true }, client) { "2026-12-15" }

        val firstSid = vm.currentSessionId.value
        vm.sendMessage("What is Force?", "en")
        advanceUntilIdle()
        assertEquals(2, repo.messagesFlow.value.size)

        // Regenerate updates answer cleanly
        client.replyText = "Force = Mass × Acceleration (F = ma)."
        vm.regenerateLastResponse("en")
        advanceUntilIdle()
        assertTrue(repo.messagesFlow.value.last().text.contains("F = ma"))

        // Start new chat creates fresh conversationId
        vm.startNewChat()
        val secondSid = vm.currentSessionId.value
        assertTrue(secondSid != firstSid)
        vm.sendMessage("Define Velocity", "en")
        advanceUntilIdle()
        assertEquals(2, repo.conversationsFlow.value.size)

        // Switch back and clear
        vm.selectSession(firstSid)
        assertEquals(firstSid, vm.currentSessionId.value)
        vm.clearCurrentChat()
        advanceUntilIdle()
        assertTrue(repo.conversationsFlow.value.none { it.conversationId == firstSid })
    }

    @Test
    fun scenario_10_unauthorized_disabled_class_and_disabled_global_rejected() = runTest {
        val repo = FakeAiRepository()
        val client = FakeGeminiTeacherClient()

        // Blank UID rejected
        val unauthVm = AiAssistantViewModel(repo, "", { true }, client) { "2026-12-15" }
        unauthVm.sendMessage("Hello", "en")
        assertTrue(unauthVm.chatUiState.value is AiChatUiState.Error)

        // Disabled class rejected
        val vm = AiAssistantViewModel(repo, "test_student", { true }, client) { "2026-12-15" }
        vm.updateUserContext("Rohit", "student", "Class 10", "CBSE", "en")
        repo.configFlow.value = AiConfig(enabled = true, disabledClasses = listOf("Class 10"))
        delay(50)
        advanceUntilIdle()
        vm.sendMessage("Help me", "en")
        assertTrue((vm.chatUiState.value as? AiChatUiState.Error)?.message?.contains("Class 10") == true)

        // Global disabled rejected
        repo.configFlow.value = AiConfig(enabled = false, disabledClasses = emptyList())
        advanceUntilIdle()
        vm.sendMessage("Help me", "en")
        assertTrue((vm.chatUiState.value as? AiChatUiState.Error)?.message?.contains("Administrator") == true)
    }

    @Test
    fun scenario_11_12_quota_fallback_daily_cap_and_network_failure() = runTest {
        val repo = FakeAiRepository()
        val client = FakeGeminiTeacherClient()
        var online = true
        val vm = AiAssistantViewModel(repo, "test_student", { online }, client) { "2026-12-15" }

        // Network offline blocks call cleanly
        online = false
        vm.sendMessage("Test offline", "en")
        assertTrue((vm.chatUiState.value as? AiChatUiState.Error)?.message?.contains("internet", ignoreCase = true) == true)

        // Back online; primary model hits 429 quota -> auto-failover to fallbackModel succeeds!
        online = true
        client.failPrimaryWithQuota = true
        vm.sendMessage("Explain Ohm's Law", "en")
        advanceUntilIdle()
        assertEquals("gemini-3.5-flash-lite", client.lastModelCalled)
        assertEquals("gemini-3.5-flash-lite", repo.messagesFlow.value.last().modelUsed)

        // Both models hitting quota produces friendly rate-limit error
        client.failAllWithQuota = true
        vm.sendMessage("Another question", "en")
        advanceUntilIdle()
        assertTrue((vm.chatUiState.value as? AiChatUiState.Error)?.message?.contains("rate limit", ignoreCase = true) == true)

        // Daily limit cap enforced in VM
        client.failPrimaryWithQuota = false
        client.failAllWithQuota = false
        repo.configFlow.value = AiConfig(dailyLimitPerUser = 1L)
        advanceUntilIdle()
        vm.sendMessage("Over quota question", "en")
        assertTrue((vm.chatUiState.value as? AiChatUiState.Error)?.message?.contains("Daily AI limit") == true)
    }

    @Test
    fun scenario_6_7_ui_branding_voice_playback_copy_and_editable_prompt() {
        var sentPrompt: String? = null
        val msgs = listOf(
            AiMessage(
                id = "m1",
                conversationId = "s1",
                userId = "u1",
                sender = "user",
                text = "What is gravity?",
                language = "en"
            ),
            AiMessage(
                id = "m2",
                conversationId = "s1",
                userId = "u1",
                sender = "assistant",
                text = "# Gravity\n**Gravity** pulls objects toward Earth.",
                language = "en",
                modelUsed = "gemini-4-hydrogen"
            )
        )

        composeRule.setContent {
            GkcPariwarTheme {
                AiAssistantScreen(
                    strings = EnglishStrings,
                    account = UserAccount(userId = "u1", fullName = "Rohit", role = "student", className = "Class 10", board = "CBSE"),
                    isOnline = true,
                    language = "en",
                    autoVoiceReply = false,
                    currentSessionId = "s1",
                    aiConfig = AiConfig(),
                    usageToday = AiUsage(requestCount = 2L),
                    conversationsState = UiState.Success(emptyList()),
                    messagesState = UiState.Success(msgs),
                    chatUiState = AiChatUiState.Idle,
                    pendingAttachment = null,
                    onToggleLanguage = {},
                    onToggleAutoVoiceReply = {},
                    onAttachImage = { _, _ -> },
                    onAttachDocument = { _, _, _ -> },
                    onAttachAudio = { _, _, _ -> },
                    onClearAttachment = {},
                    onSendMessage = { sentPrompt = it },
                    onRegenerateMessage = {},
                    onNewChat = {},
                    onClearChat = {},
                    onSelectSession = {},
                    onDeleteSession = {},
                    onOpenAiControls = {},
                    onDismissError = {}
                )
            }
        }

        // Verify branding & tagline
        composeRule.onNodeWithText("GKC AI TEACHER").assertIsDisplayed()
        composeRule.onNodeWithText("Your Personal Digital Learning Assistant.").assertIsDisplayed()
        composeRule.onNodeWithText("Today: 2/30").assertIsDisplayed()

        // Verify Copy & Regenerate controls rendered for AI answer
        composeRule.onNodeWithTag("ai_copy_m2").assertIsDisplayed()
        composeRule.onNodeWithTag("ai_regen_m2").assertIsDisplayed()

        // Verify editable text input + send works cleanly (voice input writes to same editable field)
        composeRule.onNodeWithTag("ai_prompt_input").performTextInput("Explain Newton's 1st law")
        composeRule.onNodeWithTag("ai_send_button").performClick()
        assertEquals("Explain Newton's 1st law", sentPrompt)
    }
}
