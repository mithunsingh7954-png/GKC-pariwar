package com.example.data

import android.util.Log
import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.coroutines.CancellationException
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write")
}

fun handleFirestoreError(
    exception: Throwable,
    operationType: OperationType,
    path: String?
): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val auth = FirebaseAuth.getInstance()
    val currentUser = auth.currentUser

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

enum class UserRole(val value: String) {
    STUDENT("student"),
    TEACHER("teacher"),
    ADMIN("admin");

    companion object {
        fun fromRaw(raw: String?): UserRole =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: STUDENT
    }
}

enum class MaterialType(val value: String, val displayLabel: String) {
    PDF("PDF", "PDF Notes"),
    IMAGE("IMAGE", "Image"),
    DOC("DOC", "Document"),
    VIDEO("VIDEO", "Video Lesson"),
    NOTE("NOTE", "Written Note");

    companion object {
        fun fromRaw(raw: String?): MaterialType =
            entries.firstOrNull { it.value.equals(raw, ignoreCase = true) } ?: NOTE
    }
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val mobileNumber: String = "",
    val role: String = "student",
    val className: String = "Class 10",
    val board: String = "CBSE",
    val section: String = "A",
    val preferredLanguage: String = "en",
    val photoUrl: String = "",
    val profileCompleted: Boolean = true,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TeacherWhitelist(
    @DocumentId val id: String = "",
    val slotId: String = "",
    val teacherEmail: String = "",
    val teacherUid: String = "",
    val teacherPhone: String = "",
    val fullName: String = "",
    val subject: String = "",
    val qualification: String = "",
    val designation: String = "Faculty",
    val status: String = "ACTIVE",
    val claimedByUid: String = "",
    val active: Boolean = true,
    val permissions: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TeacherProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val slotId: String = "",
    val fullName: String = "",
    val qualification: String = "",
    val subject: String = "",
    val designation: String = "",
    val mobileNumber: String = "",
    val email: String = "",
    val bio: String = "",
    val photoUrl: String = "",
    val active: Boolean = true,
    val published: Boolean = true,
    val permissions: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudentProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val mobileNumber: String = "",
    val className: String = "Class 10",
    val board: String = "CBSE",
    val section: String = "A",
    val rollNumber: String = "",
    val parentContact: String = "",
    val attendancePercent: Long = 90L,
    val averageScore: Long = 0L,
    val profileCompleted: Boolean = true,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CoachingClass(
    @DocumentId val id: String = "",
    val name: String = "",
    val board: String = "BOTH",
    val section: String = "A",
    val schedule: String = "",
    val description: String = "",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SubjectItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val className: String = "Class 10",
    val board: String = "CBSE",
    val teacherId: String = "",
    val teacherName: String = "",
    val createdBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StudyMaterial(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val chapter: String = "",
    val materialType: String = "NOTE",
    val className: String = "Class 10",
    val board: String = "CBSE",
    val subject: String = "",
    val fileUrl: String = "",
    val fileName: String = "",
    val fileSizeLabel: String = "",
    val contentPreview: String = "",
    val teacherId: String = "",
    val teacherName: String = "",
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Homework(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val className: String = "Class 10",
    val board: String = "CBSE",
    val subject: String = "",
    val dueDateLabel: String = "",
    val attachmentName: String = "",
    val attachmentUrl: String = "",
    val teacherId: String = "",
    val teacherName: String = "",
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class HomeworkSubmission(
    @DocumentId val id: String = "",
    val homeworkId: String = "",
    val homeworkTitle: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val className: String = "",
    val board: String = "",
    val answerText: String = "",
    val attachmentName: String = "",
    val attachmentUrl: String = "",
    val status: String = "SUBMITTED",
    val teacherFeedback: String = "",
    val reviewedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Assignment(
    @DocumentId val id: String = "",
    val title: String = "",
    val description: String = "",
    val className: String = "Class 10",
    val board: String = "CBSE",
    val subject: String = "",
    val dueDateLabel: String = "",
    val maxMarks: Long = 20L,
    val attachmentName: String = "",
    val attachmentUrl: String = "",
    val teacherId: String = "",
    val teacherName: String = "",
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Submission(
    @DocumentId val id: String = "",
    val assignmentId: String = "",
    val assignmentTitle: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val className: String = "",
    val answerText: String = "",
    val attachmentName: String = "",
    val attachmentUrl: String = "",
    val status: String = "SUBMITTED",
    val marksObtained: Long? = null,
    val teacherFeedback: String = "",
    val gradedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExamQuestion(
    val question: String = "",
    val options: List<String> = emptyList(),
    val correctIndex: Long = 0L,
    val marks: Long = 1L
)

@Keep
@IgnoreExtraProperties
data class Examination(
    @DocumentId val id: String = "",
    val title: String = "",
    val subject: String = "",
    val className: String = "Class 10",
    val board: String = "CBSE",
    val durationMinutes: Long = 20L,
    val totalMarks: Long = 10L,
    val questions: List<ExamQuestion> = emptyList(),
    val teacherId: String = "",
    val teacherName: String = "",
    val published: Boolean = true,
    val closed: Boolean = false,
    val resultsPublished: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExamSubmission(
    @DocumentId val id: String = "",
    val examId: String = "",
    val examTitle: String = "",
    val subject: String = "",
    val className: String = "",
    val board: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val selectedAnswers: Map<String, Long> = emptyMap(),
    val score: Long = 0L,
    val totalMarks: Long = 10L,
    val percentage: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExamResult(
    @DocumentId val id: String = "",
    val examId: String = "",
    val examTitle: String = "",
    val subject: String = "",
    val className: String = "",
    val board: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val score: Long = 0L,
    val totalMarks: Long = 10L,
    val percentage: Long = 0L,
    val remarks: String = "",
    val evaluatedBy: String = "",
    val published: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Announcement(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val category: String = "GENERAL",
    val targetClass: String = "All",
    val targetBoard: String = "ALL",
    val priority: String = "NORMAL",
    val noticeDate: String = "",
    val attachmentUrl: String = "",
    val attachmentName: String = "",
    val published: Boolean = true,
    val authorId: String = "",
    val authorName: String = "",
    val authorRole: String = "teacher",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "INFO",
    val targetAudience: String = "USER",
    val targetClass: String = "All",
    val targetBoard: String = "ALL",
    val relatedId: String = "",
    val targetRoute: String = "notifications",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = "",
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationToken(
    @DocumentId val id: String = "",
    val userId: String = "",
    val token: String = "",
    val role: String = "student",
    val className: String = "Class 10",
    val board: String = "CBSE",
    val platform: String = "android",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NotificationHistoryRecord(
    @DocumentId val id: String = "",
    val title: String = "",
    val message: String = "",
    val category: String = "GENERAL",
    val targetAudience: String = "ALL_STUDENTS",
    val targetClass: String = "All",
    val targetBoard: String = "ALL",
    val relatedId: String = "",
    val targetRoute: String = "notices",
    val recipientCount: Long = 0L,
    val sentBy: String = "",
    val sentByName: String = "",
    val sentByRole: String = "teacher",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdmissionEnquiry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentName: String = "",
    val parentName: String = "",
    val contactNumber: String = "",
    val className: String = "Class 10",
    val board: String = "CBSE",
    val message: String = "",
    val status: String = "NEW",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessageRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sessionId: String = "default",
    val sender: String = "user",
    val text: String = "",
    val attachmentLabel: String = "",
    val language: String = "en",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiConversation(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val userId: String = "",
    val title: String = "New Learning Session",
    val className: String = "",
    val board: String = "",
    val language: String = "en",
    val messageCount: Long = 0L,
    val lastMessagePreview: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiMessage(
    @DocumentId val id: String = "",
    val conversationId: String = "",
    val userId: String = "",
    val sender: String = "user",
    val text: String = "",
    val attachmentLabel: String = "",
    val attachmentType: String = "NONE",
    val attachmentSizeKb: Long = 0L,
    val language: String = "en",
    val modelUsed: String = "",
    val status: String = "COMPLETED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiUsage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val className: String = "",
    val board: String = "",
    val dateKey: String = "",
    val requestCount: Long = 0L,
    val attachmentCount: Long = 0L,
    val lastModelUsed: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiConfig(
    @DocumentId val id: String = "",
    val enabled: Boolean = true,
    val disabledClasses: List<String> = emptyList(),
    val activeModel: String = "gemini-4-hydrogen",
    val fallbackModel: String = "gemini-3.5-flash-lite",
    val dailyLimitPerUser: Long = 30L,
    val allowImageInput: Boolean = true,
    val allowPdfInput: Boolean = true,
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppSetting(
    @DocumentId val id: String = "",
    val instituteName: String = "Gyan Kunj Classes",
    val appName: String = "GKC PARIWAR",
    val logoUrl: String = "",
    val tagline: String = "One Platform. Complete Learning.",
    val address: String = "Baraipura Chowk, West of Hanuman Mandir, Begusarai, Bihar, India",
    val contactPhone: String = "+919905323709",
    val contactEmail: String = "",
    val weeklyTestSchedule: String = "Every Sunday 9:00 AM - 11:00 AM",
    val officeHours: String = "Mon–Sat, 7:00 AM – 7:00 PM",
    val aboutText: String = "",
    val admissionInfo: String = "",
    val importantNotice: String = "",
    val locationVerified: Boolean = false,
    val admissionOpen: Boolean = true,
    val defaultLanguage: String = "en",
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminActivityLog(
    @DocumentId val id: String = "",
    val actionType: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val summary: String = "",
    val actorUid: String = "",
    val actorName: String = "",
    val actorRole: String = "admin",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AdminSettings(
    @DocumentId val id: String = "",
    val adminEmails: List<String> = listOf(CoachingCatalog.ADMIN_EMAIL),
    val adminUids: List<String> = emptyList(),
    val maxTeacherSlots: Long = 5L,
    val instituteName: String = CoachingCatalog.INSTITUTE_NAME,
    val tagline: String = CoachingCatalog.TAGLINE,
    val contactPhone: String = CoachingCatalog.ADMIN_PHONE,
    val updatedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object CoachingCatalog {
    val classesList = (1..12).map { "Class $it" }
    val boardsList = listOf("CBSE", "BSEB")
    val sectionsList = listOf("A", "B", "C")
    val subjectsList = listOf(
        "Mathematics",
        "Science",
        "Physics",
        "Chemistry",
        "Biology",
        "English",
        "Hindi",
        "Social Science",
        "Computer Science",
        "General Studies"
    )
    val supportedAiModels = listOf(
        "gemini-4-hydrogen" to "Gemini 4 Hydrogen (Default Free Tier)",
        "gemini-3.5-flash-lite" to "Gemini 3.5 Flash-Lite (Ultra Fast)",
        "gemini-3.8-flash" to "Gemini 3.8 Flash (Balanced)"
    )
    val teacherSlots = listOf("slot_1", "slot_2", "slot_3", "slot_4", "slot_5")
    val teacherPermissions = listOf(
        "STUDY_MATERIALS" to "Study Materials",
        "HOMEWORK" to "Homework",
        "ASSIGNMENTS" to "Assignments",
        "EXAMS" to "Examinations",
        "NOTICES" to "Notice Board",
        "STUDENTS" to "Student Progress"
    )
    val announcementCategories = listOf(
        "GENERAL" to "General Notice",
        "EXAM_NOTICE" to "Examination Notice",
        "HOMEWORK_NOTICE" to "Homework Notice",
        "HOLIDAY" to "Holiday Notice",
        "ADMISSION" to "Admission Notice",
        "IMPORTANT" to "Important Announcement"
    )
    const val INSTITUTE_NAME = "Gyan Kunj Classes"
    const val APP_BRAND = "GKC PARIWAR"
    const val TAGLINE = "One Platform. Complete Learning."
    const val ADDRESS = "Baraipura Chowk, West of Hanuman Mandir, Begusarai, Bihar, India"
    const val ADMIN_EMAIL = "mithunsingh7954@gmail.com"
    const val ADMIN_PHONE = "+919905323709"
}
