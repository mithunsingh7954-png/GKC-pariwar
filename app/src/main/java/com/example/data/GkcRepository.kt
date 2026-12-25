package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

interface AiAssistantRepository {
    fun observeAiConfig(): Flow<AiConfig>
    fun observeMyAiUsageToday(uid: String, dateKey: String): Flow<AiUsage?>
    fun observeAiConversations(uid: String): Flow<List<AiConversation>>
    fun observeAiMessages(uid: String): Flow<List<AiMessage>>
    suspend fun upsertAiConversation(
        conversationId: String,
        title: String,
        className: String,
        board: String,
        language: String,
        messageCount: Long,
        lastMessagePreview: String
    ): Result<Unit>
    suspend fun saveAiMessage(
        conversationId: String,
        sender: String,
        text: String,
        language: String,
        attachmentLabel: String = "",
        attachmentType: String = "NONE",
        attachmentSizeKb: Long = 0L,
        modelUsed: String = "",
        status: String = "COMPLETED",
        messageId: String? = null
    ): Result<String>
    suspend fun updateAiMessage(
        messageId: String,
        text: String,
        status: String = "COMPLETED",
        modelUsed: String = ""
    ): Result<Unit>
    suspend fun recordAiUsage(
        dateKey: String,
        userName: String,
        className: String,
        board: String,
        hasAttachment: Boolean,
        modelUsed: String
    ): Result<AiUsage>
    suspend fun deleteAiConversation(uid: String, conversationId: String): Result<Unit>
    suspend fun clearAllAiConversations(uid: String): Result<Unit>
}

class GkcRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : AiAssistantRepository {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> safeSnapshotFlow(path: String, stream: Flow<T>): Flow<T> = flow {
        val uid = requireUserId()
        emitAll(
            stream.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
        )
    }

    // --- USER & ROLE ---

    fun observeUserAccount(uid: String): Flow<UserAccount?> =
        safeSnapshotFlow(
            "users/$uid",
            db.collection("users").document(uid).snapshots().map { snap ->
                if (snap.exists()) {
                    snap.toObject(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
            }
        )

    fun observeAllUsers(): Flow<List<UserAccount>> =
        safeSnapshotFlow(
            "users",
            db.collection("users").limit(100).snapshots().map { snap ->
                snap.toObjects(UserAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        )

    suspend fun isCurrentUserAdminAllowlisted(): Boolean {
        val user = auth.currentUser ?: return false
        return checkAdminAllowlist(user)
    }

    private suspend fun checkAdminAllowlist(user: com.google.firebase.auth.FirebaseUser): Boolean {
        // IMPORTANT: Mobile number alone NEVER grants administrator privileges.
        val verifiedEmail = user.email?.takeIf { it.isNotBlank() && user.isEmailVerified }
        if (verifiedEmail.equals(CoachingCatalog.ADMIN_EMAIL, ignoreCase = true)) {
            return true
        }
        val adminDocExists = try {
            db.collection("admins").document(user.uid).get().await().exists()
        } catch (_: Exception) {
            false
        }
        if (adminDocExists) return true

        return try {
            val snap = db.collection("admin_settings").document("main").get().await()
            if (!snap.exists()) false
            else {
                val settings = snap.toObject(
                    AdminSettings::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
                val uidAllowed = settings?.adminUids?.contains(user.uid) == true
                val emailAllowed = verifiedEmail != null &&
                    settings?.adminEmails?.any { it.equals(verifiedEmail, ignoreCase = true) } == true
                uidAllowed || emailAllowed
            }
        } catch (_: Exception) {
            false
        }
    }

    suspend fun resolvePortalLogin(selectedPortal: String): Result<UserAccount?> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        val googlePhoto = user.photoUrl?.toString().orEmpty().take(500)
        val userEmail = user.email.orEmpty().trim().lowercase()
        val displayName = user.displayName?.takeIf { it.isNotBlank() }
            ?: userEmail.substringBefore("@").takeIf { it.isNotBlank() }
            ?: "GKC Learner"

        return when (selectedPortal) {
            "admin" -> {
                if (!checkAdminAllowlist(user)) {
                    Result.failure(
                        IllegalAccessException(
                            "Administrator Access Denied: Your Google account (${user.email ?: uid}) is not in the verified Administrator allowlist. Mobile number alone does not grant Admin access."
                        )
                    )
                } else {
                    switchAdminBetweenAdminAndTeacherRole("admin").fold(
                        onSuccess = {
                            val acc = db.collection("users").document(uid).get().await().toObject(
                                UserAccount::class.java,
                                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                            )
                            Result.success(acc)
                        },
                        onFailure = { Result.failure(it) }
                    )
                }
            }

            "teacher" -> {
                claimAuthorizedTeacherSlot().fold(
                    onSuccess = {
                        val acc = db.collection("users").document(uid).get().await().toObject(
                            UserAccount::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                        Result.success(acc)
                    },
                    onFailure = { Result.failure(it) }
                )
            }

            else -> {
                try {
                    val docRef = db.collection("users").document(uid)
                    val snap = docRef.get().await()
                    if (snap.exists()) {
                        val existing = snap.toObject(
                            UserAccount::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                        if (existing?.role == "admin") {
                            seedDefaultInstituteDataIfEmpty(uid)
                        }
                        Result.success(existing)
                    } else {
                        // Automatically create student profile immediately after first successful Google login
                        val userPayload = mapOf(
                            "userId" to uid,
                            "fullName" to displayName.take(100),
                            "email" to (userEmail.ifBlank { "student@gkcpariwar.in" }).take(160),
                            "mobileNumber" to (user.phoneNumber.orEmpty().take(20)),
                            "role" to "student",
                            "className" to "Class 10",
                            "board" to "CBSE",
                            "section" to "A",
                            "preferredLanguage" to "en",
                            "photoUrl" to googlePhoto,
                            "profileCompleted" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        docRef.set(userPayload).await()

                        val studentRef = db.collection("students").document(uid)
                        if (!studentRef.get().await().exists()) {
                            studentRef.set(
                                mapOf(
                                    "userId" to uid,
                                    "fullName" to displayName.take(100),
                                    "email" to (userEmail.ifBlank { "student@gkcpariwar.in" }).take(160),
                                    "photoUrl" to googlePhoto,
                                    "mobileNumber" to (user.phoneNumber.orEmpty().take(20)),
                                    "className" to "Class 10",
                                    "board" to "CBSE",
                                    "section" to "A",
                                    "parentContact" to "",
                                    "attendancePercent" to 100L,
                                    "averageScore" to 0L,
                                    "profileCompleted" to false,
                                    "createdAt" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                            notifyActiveTeachersBestEffort(
                                title = "New Student Registration",
                                body = "${displayName.take(60)} joined GKC Pariwar (Class 10 • CBSE).",
                                category = "REGISTRATION",
                                relatedId = uid,
                                targetRoute = "teacher_students",
                                senderName = displayName.take(80),
                                senderRole = "student"
                            )
                        }

                        val created = docRef.get().await().toObject(
                            UserAccount::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                        Result.success(created)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    handleFirestoreError(e, OperationType.WRITE, "users/$uid")
                    Result.failure(e)
                }
            }
        }
    }

    suspend fun ensureInitialAdminAccountIfMatched(preferredPortal: String = "student"): Result<UserAccount?> =
        resolvePortalLogin(preferredPortal)

    suspend fun switchAdminBetweenAdminAndTeacherRole(targetRole: String): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        if (!checkAdminAllowlist(user)) {
            return Result.failure(
                IllegalAccessException(
                    "Administrator privileges require a verified Admin Google account."
                )
            )
        }
        val uid = user.uid
        val googlePhoto = user.photoUrl?.toString().orEmpty().take(500)
        return try {
            val cleanRole = if (targetRole == "teacher") "teacher" else "admin"
            if (cleanRole == "teacher") {
                val teacherRef = db.collection("teachers").document(uid)
                if (!teacherRef.get().await().exists()) {
                    teacherRef.set(
                        mapOf(
                            "userId" to uid,
                            "slotId" to "slot_1",
                            "fullName" to (user.displayName?.takeIf { it.isNotBlank() } ?: "Teacher 1 (Lead Faculty)"),
                            "qualification" to "Senior Faculty",
                            "subject" to "Mathematics & Science",
                            "designation" to "Lead Faculty",
                            "mobileNumber" to CoachingCatalog.ADMIN_PHONE,
                            "email" to (user.email ?: CoachingCatalog.ADMIN_EMAIL),
                            "bio" to "Lead Faculty at Gyan Kunj Classes, Begusarai",
                            "photoUrl" to googlePhoto,
                            "active" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            val userRef = db.collection("users").document(uid)
            if (!userRef.get().await().exists()) {
                userRef.set(
                    mapOf(
                        "userId" to uid,
                        "fullName" to (user.displayName?.takeIf { it.isNotBlank() } ?: "GKC Administrator"),
                        "email" to (user.email ?: CoachingCatalog.ADMIN_EMAIL),
                        "mobileNumber" to (user.phoneNumber?.takeIf { it.isNotBlank() } ?: CoachingCatalog.ADMIN_PHONE),
                        "role" to cleanRole,
                        "className" to "All",
                        "board" to "ALL",
                        "section" to if (cleanRole == "admin") "Admin" else "Faculty",
                        "preferredLanguage" to "en",
                        "photoUrl" to googlePhoto,
                        "profileCompleted" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                userRef.update(
                    mapOf(
                        "role" to cleanRole,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            if (cleanRole == "admin") {
                seedDefaultInstituteDataIfEmpty(uid)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    private suspend fun seedDefaultInstituteDataIfEmpty(adminUid: String) {
        try {
            val adminSettingsRef = db.collection("admin_settings").document("main")
            if (!adminSettingsRef.get().await().exists()) {
                adminSettingsRef.set(
                    mapOf(
                        "adminEmails" to listOf(CoachingCatalog.ADMIN_EMAIL),
                        "adminUids" to listOf(adminUid),
                        "maxTeacherSlots" to 5L,
                        "instituteName" to CoachingCatalog.INSTITUTE_NAME,
                        "tagline" to CoachingCatalog.TAGLINE,
                        "contactPhone" to CoachingCatalog.ADMIN_PHONE,
                        "updatedBy" to adminUid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val settingsRef = db.collection("app_settings").document("main")
            if (!settingsRef.get().await().exists()) {
                settingsRef.set(
                    mapOf(
                        "instituteName" to CoachingCatalog.INSTITUTE_NAME,
                        "tagline" to CoachingCatalog.TAGLINE,
                        "address" to CoachingCatalog.ADDRESS,
                        "contactPhone" to CoachingCatalog.ADMIN_PHONE,
                        "contactEmail" to CoachingCatalog.ADMIN_EMAIL,
                        "weeklyTestSchedule" to "Every Sunday 9:00 AM - 11:00 AM",
                        "defaultLanguage" to "en",
                        "updatedBy" to adminUid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Seed exactly 5 teacher slots with manual Admin email/UID authorization
            val defaultSlots = listOf(
                mapOf(
                    "slotId" to "slot_1",
                    "teacherEmail" to CoachingCatalog.ADMIN_EMAIL,
                    "teacherUid" to adminUid,
                    "teacherPhone" to "+919905323709",
                    "fullName" to "Teacher 1 (Lead Faculty)",
                    "subject" to "Mathematics & Science",
                    "qualification" to "Senior Faculty",
                    "designation" to "Lead Faculty",
                    "status" to "ACTIVE",
                    "claimedByUid" to "",
                    "active" to true
                ),
                mapOf(
                    "slotId" to "slot_2",
                    "teacherEmail" to "",
                    "teacherUid" to "",
                    "teacherPhone" to "+917462902870",
                    "fullName" to "Teacher 2 (Faculty)",
                    "subject" to "Science & Mathematics",
                    "qualification" to "Faculty",
                    "designation" to "Subject Teacher",
                    "status" to "ACTIVE",
                    "claimedByUid" to "",
                    "active" to true
                ),
                mapOf(
                    "slotId" to "slot_3",
                    "teacherEmail" to "",
                    "teacherUid" to "",
                    "teacherPhone" to "+917546997648",
                    "fullName" to "Teacher 3 (Pending Confirmation)",
                    "subject" to "Pending Subject",
                    "qualification" to "Pending Confirmation",
                    "designation" to "Faculty",
                    "status" to "PENDING_CONFIRMATION",
                    "claimedByUid" to "",
                    "active" to false
                ),
                mapOf(
                    "slotId" to "slot_4",
                    "teacherEmail" to "",
                    "teacherUid" to "",
                    "teacherPhone" to "",
                    "fullName" to "RESERVED - NOT CONFIGURED",
                    "subject" to "Reserved Slot",
                    "qualification" to "Not Configured",
                    "designation" to "Reserved",
                    "status" to "RESERVED_NOT_CONFIGURED",
                    "claimedByUid" to "",
                    "active" to false
                ),
                mapOf(
                    "slotId" to "slot_5",
                    "teacherEmail" to "",
                    "teacherUid" to "",
                    "teacherPhone" to "",
                    "fullName" to "RESERVED - NOT CONFIGURED",
                    "subject" to "Reserved Slot",
                    "qualification" to "Not Configured",
                    "designation" to "Reserved",
                    "status" to "RESERVED_NOT_CONFIGURED",
                    "claimedByUid" to "",
                    "active" to false
                )
            )
            for (slotData in defaultSlots) {
                val sid = slotData["slotId"] as String
                val slotRef = db.collection("teacher_whitelist").document(sid)
                if (!slotRef.get().await().exists()) {
                    slotRef.set(
                        slotData + mapOf(
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
        } catch (_: Exception) {
        }
    }

    suspend fun registerOrUpdateStudent(
        fullName: String,
        mobileNumber: String,
        className: String,
        board: String,
        section: String,
        parentContact: String = "",
        preferredLanguage: String = "en"
    ): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        val googlePhoto = user.photoUrl?.toString().orEmpty().take(500)
        val userEmail = (user.email ?: "student@gkcpariwar.in").take(160)
        return try {
            require(fullName.trim().length >= 2) { "Full name must be at least 2 characters." }
            val resolvedPhone = when {
                !user.phoneNumber.isNullOrBlank() -> user.phoneNumber.orEmpty().trim()
                mobileNumber.isNotBlank() -> normalizeIndianPhone(mobileNumber)
                else -> ""
            }.take(20)
            if (resolvedPhone.isNotBlank()) {
                require(resolvedPhone.length >= 6) { "Enter a valid mobile number or leave blank." }
            }

            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            if (!userSnap.exists()) {
                userRef.set(
                    mapOf(
                        "userId" to uid,
                        "fullName" to fullName.trim().take(100),
                        "email" to userEmail,
                        "mobileNumber" to resolvedPhone,
                        "role" to "student",
                        "className" to className,
                        "board" to board,
                        "section" to section.trim().ifBlank { "A" }.take(20),
                        "preferredLanguage" to preferredLanguage,
                        "photoUrl" to googlePhoto,
                        "profileCompleted" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                userRef.update(
                    mapOf(
                        "fullName" to fullName.trim().take(100),
                        "mobileNumber" to resolvedPhone,
                        "className" to className,
                        "board" to board,
                        "section" to section.trim().ifBlank { "A" }.take(20),
                        "preferredLanguage" to preferredLanguage,
                        "photoUrl" to googlePhoto,
                        "profileCompleted" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val studentRef = db.collection("students").document(uid)
            val studentSnap = studentRef.get().await()
            if (!studentSnap.exists()) {
                studentRef.set(
                    mapOf(
                        "userId" to uid,
                        "fullName" to fullName.trim().take(100),
                        "email" to userEmail,
                        "photoUrl" to googlePhoto,
                        "mobileNumber" to resolvedPhone,
                        "className" to className,
                        "board" to board,
                        "section" to section.trim().ifBlank { "A" }.take(20),
                        "parentContact" to parentContact.trim().take(20),
                        "attendancePercent" to 100L,
                        "averageScore" to 0L,
                        "profileCompleted" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                studentRef.update(
                    mapOf(
                        "fullName" to fullName.trim().take(100),
                        "email" to userEmail,
                        "photoUrl" to googlePhoto,
                        "mobileNumber" to resolvedPhone,
                        "className" to className,
                        "board" to board,
                        "section" to section.trim().ifBlank { "A" }.take(20),
                        "parentContact" to parentContact.trim().take(20),
                        "profileCompleted" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "students/$uid")
            Result.failure(e)
        }
    }

    suspend fun claimAuthorizedTeacherSlot(): Result<Unit> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Not signed in"))
        val uid = user.uid
        val tokenEmail = user.email.orEmpty().trim().lowercase()
        val googlePhoto = user.photoUrl?.toString().orEmpty().take(500)
        return try {
            // Teachers MUST be authorized manually by Admin using their verified Google email or Google UID.
            val matchingSlots = mutableListOf<TeacherWhitelist>()
            if (tokenEmail.isNotBlank() && user.isEmailVerified) {
                matchingSlots += db.collection("teacher_whitelist")
                    .whereEqualTo("teacherEmail", tokenEmail)
                    .get()
                    .await()
                    .toObjects(TeacherWhitelist::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            if (matchingSlots.isEmpty()) {
                matchingSlots += db.collection("teacher_whitelist")
                    .whereEqualTo("teacherUid", uid)
                    .get()
                    .await()
                    .toObjects(TeacherWhitelist::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }

            val candidate = matchingSlots.firstOrNull()
                ?: return Result.failure(
                    IllegalAccessException(
                        "Unauthorized Teacher Access: Your Google account (${user.email ?: uid}) is not authorized in the 5-teacher whitelist. Ask the Admin to add your verified Google email or UID."
                    )
                )

            if (candidate.status == "PENDING_CONFIRMATION") {
                return Result.failure(
                    IllegalAccessException(
                        "Pending Confirmation: This teacher slot (${candidate.slotId}) is awaiting Administrator confirmation and cannot log in yet."
                    )
                )
            }
            if (!candidate.active || candidate.status != "ACTIVE") {
                return Result.failure(
                    IllegalAccessException(
                        "Slot Inactive: This teacher slot (${candidate.slotId}) is reserved/not configured."
                    )
                )
            }

            // 1. Claim whitelist slot on backend (Firestore rules enforce verified Google email or teacherUid match)
            db.collection("teacher_whitelist").document(candidate.slotId).update(
                mapOf(
                    "claimedByUid" to uid,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            // 2. Create/activate /teachers/{uid}
            val teacherRef = db.collection("teachers").document(uid)
            val teacherSnap = teacherRef.get().await()
            if (!teacherSnap.exists()) {
                teacherRef.set(
                    mapOf(
                        "userId" to uid,
                        "slotId" to candidate.slotId,
                        "fullName" to candidate.fullName,
                        "qualification" to candidate.qualification.ifBlank { "M.Sc. / B.Ed." },
                        "subject" to candidate.subject,
                        "designation" to candidate.designation.ifBlank { "Faculty" },
                        "mobileNumber" to candidate.teacherPhone,
                        "email" to candidate.teacherEmail.ifBlank { tokenEmail },
                        "bio" to "Faculty at Gyan Kunj Classes, Begusarai",
                        "photoUrl" to googlePhoto,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // 3. Ensure /users/{uid} has role = 'teacher'
            val userRef = db.collection("users").document(uid)
            val userSnap = userRef.get().await()
            if (!userSnap.exists()) {
                userRef.set(
                    mapOf(
                        "userId" to uid,
                        "fullName" to candidate.fullName,
                        "email" to candidate.teacherEmail.ifBlank { tokenEmail.ifBlank { "teacher@gkcpariwar.in" } },
                        "mobileNumber" to candidate.teacherPhone,
                        "role" to "teacher",
                        "className" to "All",
                        "board" to "ALL",
                        "section" to "Faculty",
                        "preferredLanguage" to "en",
                        "photoUrl" to googlePhoto,
                        "profileCompleted" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                userRef.update(
                    mapOf(
                        "role" to "teacher",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "teacher_whitelist")
            Result.failure(e)
        }
    }

    suspend fun updatePreferredLanguage(language: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            val userRef = db.collection("users").document(uid)
            if (userRef.get().await().exists()) {
                userRef.update(
                    mapOf(
                        "preferredLanguage" to if (language == "hi") "hi" else "en",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    // --- TEACHER WHITELIST (ADMIN, MAX 5 SLOTS) ---

    fun observeTeacherWhitelist(): Flow<List<TeacherWhitelist>> =
        safeSnapshotFlow(
            "teacher_whitelist",
            db.collection("teacher_whitelist").snapshots().map { snap ->
                snap.toObjects(TeacherWhitelist::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.slotId }
            }
        )

    suspend fun saveTeacherWhitelistSlot(
        slotId: String,
        teacherEmail: String,
        teacherUid: String,
        teacherPhone: String,
        fullName: String,
        subject: String,
        qualification: String,
        designation: String,
        status: String,
        active: Boolean,
        permissions: List<String> = emptyList()
    ): Result<Unit> {
        return try {
            requireUserId()
            require(slotId in CoachingCatalog.teacherSlots) { "Only 5 teacher slots (slot_1..slot_5) are permitted." }
            val cleanStatus = when (status) {
                "ACTIVE", "PENDING_CONFIRMATION", "RESERVED_NOT_CONFIGURED" -> status
                else -> "RESERVED_NOT_CONFIGURED"
            }
            val effectiveActive = active && cleanStatus == "ACTIVE"
            val normalizedPhone = if (teacherPhone.isNotBlank()) normalizeIndianPhone(teacherPhone) else ""
            val cleanPerms = permissions.map { it.trim().uppercase() }.filter { it.isNotBlank() }.distinct().take(15)
            if (cleanStatus != "RESERVED_NOT_CONFIGURED") {
                require(teacherEmail.trim().contains("@") || teacherUid.trim().isNotBlank() || normalizedPhone.length >= 6) {
                    "Provide a verified Google email or Google UID for teacher login."
                }
            }
            require(fullName.trim().length >= 2) { "Enter teacher or slot name." }

            val docRef = db.collection("teacher_whitelist").document(slotId)
            val snap = docRef.get().await()
            val claimedUid = snap.getString("claimedByUid").orEmpty().ifBlank { teacherUid.trim() }
            if (!snap.exists()) {
                docRef.set(
                    mapOf(
                        "slotId" to slotId,
                        "teacherEmail" to teacherEmail.trim().lowercase(),
                        "teacherUid" to teacherUid.trim(),
                        "teacherPhone" to normalizedPhone,
                        "fullName" to fullName.trim(),
                        "subject" to subject.trim().ifBlank { "General" },
                        "qualification" to qualification.trim(),
                        "designation" to designation.trim().ifBlank { "Faculty" },
                        "status" to cleanStatus,
                        "claimedByUid" to "",
                        "active" to effectiveActive,
                        "permissions" to cleanPerms,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.update(
                    mapOf(
                        "teacherEmail" to teacherEmail.trim().lowercase(),
                        "teacherUid" to teacherUid.trim(),
                        "teacherPhone" to normalizedPhone,
                        "fullName" to fullName.trim(),
                        "subject" to subject.trim().ifBlank { "General" },
                        "qualification" to qualification.trim(),
                        "designation" to designation.trim().ifBlank { "Faculty" },
                        "status" to cleanStatus,
                        "active" to effectiveActive,
                        "permissions" to cleanPerms,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            if (claimedUid.isNotBlank()) {
                runCatching {
                    val teacherDoc = db.collection("teachers").document(claimedUid)
                    if (teacherDoc.get().await().exists()) {
                        teacherDoc.update(
                            mapOf(
                                "active" to effectiveActive,
                                "permissions" to cleanPerms,
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        ).await()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "teacher_whitelist/$slotId")
            Result.failure(e)
        }
    }

    suspend fun setTeacherAccessActive(
        slotId: String,
        teacherUid: String?,
        active: Boolean
    ): Result<Unit> =
        try {
            requireUserId()
            val slotRef = db.collection("teacher_whitelist").document(slotId)
            val snap = slotRef.get().await()
            if (snap.exists()) {
                slotRef.update(
                    mapOf(
                        "active" to active,
                        "status" to if (active) "ACTIVE" else "PENDING_CONFIRMATION",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            val resolvedUid = teacherUid?.takeIf { it.isNotBlank() }
                ?: snap.getString("claimedByUid").orEmpty().ifBlank { snap.getString("teacherUid").orEmpty() }
            if (resolvedUid.isNotBlank()) {
                val teacherRef = db.collection("teachers").document(resolvedUid)
                if (teacherRef.get().await().exists()) {
                    teacherRef.update(
                        mapOf(
                            "active" to active,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "teacher_whitelist/$slotId")
            Result.failure(e)
        }

    suspend fun revokeTeacherAccess(slotId: String, teacherUid: String?): Result<Unit> =
        try {
            requireUserId()
            val slotRef = db.collection("teacher_whitelist").document(slotId)
            val snap = slotRef.get().await()
            val resolvedUid = teacherUid?.takeIf { it.isNotBlank() }
                ?: snap.getString("claimedByUid").orEmpty().ifBlank { snap.getString("teacherUid").orEmpty() }
            if (resolvedUid.isNotBlank()) {
                val teacherRef = db.collection("teachers").document(resolvedUid)
                if (teacherRef.get().await().exists()) {
                    teacherRef.update(
                        mapOf(
                            "active" to false,
                            "published" to false,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            if (snap.exists()) {
                slotRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "teacher_whitelist/$slotId")
            Result.failure(e)
        }

    suspend fun setStudentActive(studentUid: String, active: Boolean): Result<Unit> =
        try {
            requireUserId()
            val studentRef = db.collection("students").document(studentUid)
            if (studentRef.get().await().exists()) {
                studentRef.update(
                    mapOf(
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            val userRef = db.collection("users").document(studentUid)
            if (userRef.get().await().exists()) {
                userRef.update(
                    mapOf(
                        "active" to active,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "students/$studentUid")
            Result.failure(e)
        }

    suspend fun adminUpdateStudentProfile(
        studentUid: String,
        fullName: String,
        className: String,
        board: String,
        section: String,
        rollNumber: String,
        mobileNumber: String,
        parentContact: String
    ): Result<Unit> =
        try {
            requireUserId()
            require(fullName.trim().isNotEmpty()) { "Student name is required." }
            val cleanBoard = if (board.equals("BSEB", ignoreCase = true)) "BSEB" else "CBSE"
            db.collection("students").document(studentUid).update(
                mapOf(
                    "fullName" to fullName.trim().take(100),
                    "className" to className.trim().take(30),
                    "board" to cleanBoard,
                    "section" to section.trim().ifBlank { "A" }.take(20),
                    "rollNumber" to rollNumber.trim().take(30),
                    "mobileNumber" to mobileNumber.trim().take(20),
                    "parentContact" to parentContact.trim().take(20),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            val userRef = db.collection("users").document(studentUid)
            if (userRef.get().await().exists()) {
                userRef.update(
                    mapOf(
                        "fullName" to fullName.trim().take(100),
                        "className" to className.trim().take(30),
                        "board" to cleanBoard,
                        "section" to section.trim().ifBlank { "A" }.take(20),
                        "mobileNumber" to mobileNumber.trim().take(20),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "students/$studentUid")
            Result.failure(e)
        }

    fun observeAdminSettings(): Flow<AdminSettings> =
        safeSnapshotFlow(
            "admin_settings/main",
            db.collection("admin_settings").document("main").snapshots().map { snap ->
                if (snap.exists()) {
                    snap.toObject(AdminSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: AdminSettings()
                } else {
                    AdminSettings()
                }
            }
        )

    suspend fun saveAdminAllowlist(
        adminEmails: List<String>,
        adminUids: List<String>
    ): Result<Unit> =
        try {
            val uid = requireUserId()
            val cleanEmails = adminEmails.map { it.trim().lowercase() }.filter { it.contains("@") }.distinct()
                .ifEmpty { listOf(CoachingCatalog.ADMIN_EMAIL) }
            val cleanUids = adminUids.map { it.trim() }.filter { it.isNotBlank() }.distinct()
            val ref = db.collection("admin_settings").document("main")
            val exists = ref.get().await().exists()
            if (!exists) {
                ref.set(
                    mapOf(
                        "adminEmails" to cleanEmails,
                        "adminUids" to cleanUids.ifEmpty { listOf(uid) },
                        "maxTeacherSlots" to 5L,
                        "instituteName" to CoachingCatalog.INSTITUTE_NAME,
                        "tagline" to CoachingCatalog.TAGLINE,
                        "contactPhone" to CoachingCatalog.ADMIN_PHONE,
                        "updatedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "adminEmails" to cleanEmails,
                        "adminUids" to cleanUids,
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "admin_settings/main")
            Result.failure(e)
        }

    suspend fun removeTeacherWhitelistSlot(slotId: String): Result<Unit> =
        try {
            requireUserId()
            db.collection("teacher_whitelist").document(slotId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "teacher_whitelist/$slotId")
            Result.failure(e)
        }

    // --- TEACHERS DIRECTORY ---

    fun observeTeachers(): Flow<List<TeacherProfile>> =
        safeSnapshotFlow(
            "teachers",
            db.collection("teachers").snapshots().map { snap ->
                snap.toObjects(TeacherProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.slotId }
            }
        )

    suspend fun updateTeacherProfile(
        teacherUid: String,
        fullName: String,
        qualification: String,
        subject: String,
        designation: String,
        mobileNumber: String,
        email: String,
        bio: String,
        photoUrl: String?
    ): Result<Unit> {
        return try {
            requireUserId()
            require(fullName.trim().length >= 2) { "Name is too short." }
            val payload = mutableMapOf<String, Any?>(
                "fullName" to fullName.trim().take(100),
                "qualification" to qualification.trim().take(120),
                "subject" to subject.trim().take(80),
                "designation" to designation.trim().take(80),
                "mobileNumber" to mobileNumber.trim().take(20),
                "email" to email.trim().take(160),
                "bio" to bio.trim().take(500),
                "photoUrl" to photoUrl?.take(500),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            @Suppress("UNCHECKED_CAST")
            db.collection("teachers").document(teacherUid).update(payload as Map<String, Any>).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "teachers/$teacherUid")
            Result.failure(e)
        }
    }

    suspend fun setTeacherPublished(teacherUid: String, published: Boolean): Result<Unit> =
        try {
            requireUserId()
            db.collection("teachers").document(teacherUid).update(
                mapOf(
                    "published" to published,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "teachers/$teacherUid")
            Result.failure(e)
        }

    // --- STUDENTS ---

    fun observeMyStudentProfile(uid: String): Flow<StudentProfile?> =
        safeSnapshotFlow(
            "students/$uid",
            db.collection("students").document(uid).snapshots().map { snap ->
                if (snap.exists()) {
                    snap.toObject(StudentProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
            }
        )

    data class PagedStudentsResult(
        val students: List<StudentProfile>,
        val lastDocument: DocumentSnapshot?,
        val hasMore: Boolean
    )

    fun observeAllStudents(pageLimit: Long = STUDENTS_PAGE_SIZE.toLong()): Flow<List<StudentProfile>> =
        safeSnapshotFlow(
            "students",
            db.collection("students")
                .orderBy("fullName", Query.Direction.ASCENDING)
                .limit(pageLimit)
                .snapshots()
                .map { snap ->
                    snap.toObjects(StudentProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
        )

    suspend fun fetchStudentsPage(
        pageSize: Int = STUDENTS_PAGE_SIZE,
        startAfterDoc: DocumentSnapshot? = null
    ): Result<PagedStudentsResult> =
        try {
            requireUserId()
            val safeSize = pageSize.coerceIn(1, 50)
            var query: Query = db.collection("students")
                .orderBy("fullName", Query.Direction.ASCENDING)
                .limit(safeSize.toLong())
            if (startAfterDoc != null) {
                query = query.startAfter(startAfterDoc)
            }
            val snap = query.get().await()
            val items = snap.toObjects(
                StudentProfile::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            val lastDoc = snap.documents.lastOrNull()
            Result.success(
                PagedStudentsResult(
                    students = items,
                    lastDocument = lastDoc,
                    hasMore = snap.documents.size >= safeSize && lastDoc != null
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "students")
            Result.failure(e)
        }

    suspend fun updateStudentProgress(
        studentUid: String,
        rollNumber: String,
        attendancePercent: Long,
        averageScore: Long,
        className: String,
        board: String,
        section: String
    ): Result<Unit> =
        try {
            requireUserId()
            db.collection("students").document(studentUid).update(
                mapOf(
                    "rollNumber" to rollNumber.trim().take(30),
                    "attendancePercent" to attendancePercent.coerceIn(0L, 100L),
                    "averageScore" to averageScore.coerceIn(0L, 100L),
                    "className" to className,
                    "board" to board,
                    "section" to section,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "students/$studentUid")
            Result.failure(e)
        }

    // --- CLASSES & SUBJECTS ---

    fun observeClasses(): Flow<List<CoachingClass>> =
        safeSnapshotFlow(
            "classes",
            db.collection("classes").limit(50).snapshots().map { snap ->
                snap.toObjects(CoachingClass::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        )

    suspend fun createClass(name: String, board: String, section: String, schedule: String, description: String): Result<Unit> =
        try {
            val uid = requireUserId()
            val ref = db.collection("classes").document()
            ref.set(
                mapOf(
                    "name" to name.trim().take(40),
                    "board" to board,
                    "section" to section.trim().ifBlank { "A" }.take(20),
                    "schedule" to schedule.trim().take(120),
                    "description" to description.trim().take(300),
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "classes")
            Result.failure(e)
        }

    suspend fun deleteClass(classId: String): Result<Unit> =
        try {
            requireUserId()
            db.collection("classes").document(classId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "classes/$classId")
            Result.failure(e)
        }

    fun observeSubjects(): Flow<List<SubjectItem>> =
        safeSnapshotFlow(
            "subjects",
            db.collection("subjects").limit(50).snapshots().map { snap ->
                snap.toObjects(SubjectItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        )

    suspend fun createSubject(name: String, className: String, board: String, teacherName: String): Result<Unit> =
        try {
            val uid = requireUserId()
            val ref = db.collection("subjects").document()
            ref.set(
                mapOf(
                    "name" to name.trim().take(80),
                    "className" to className,
                    "board" to board,
                    "teacherId" to uid,
                    "teacherName" to teacherName.trim().take(100),
                    "createdBy" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "subjects")
            Result.failure(e)
        }

    suspend fun deleteSubject(subjectId: String): Result<Unit> =
        try {
            requireUserId()
            db.collection("subjects").document(subjectId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "subjects/$subjectId")
            Result.failure(e)
        }

    private fun <T> observeStudentClassBoardScoped(
        collectionName: String,
        studentClass: String,
        studentBoard: String,
        limitPerBranch: Long = 50L,
        requirePublished: Boolean = true,
        classField: String = "className",
        boardField: String = "board",
        idSelector: (T) -> String,
        sortKey: (T) -> Long,
        clazz: Class<T>
    ): Flow<List<T>> {
        val cleanClass = studentClass.ifBlank { "Class 10" }
        val cleanBoard = studentBoard.ifBlank { "CBSE" }
        val allowedClasses = listOf(cleanClass, "All").distinct()
        val allowedBoards = listOf(cleanBoard, "BOTH", "ALL").distinct()

        val branchFlows = allowedBoards.map { boardKey ->
            var query = db.collection(collectionName)
                .whereIn(classField, allowedClasses)
                .whereEqualTo(boardField, boardKey)
            if (requirePublished) {
                query = query.whereEqualTo("published", true)
            }
            query.limit(limitPerBranch).snapshots().map { snap ->
                snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
        }
        return safeSnapshotFlow(
            collectionName,
            combine(branchFlows) { results ->
                results.flatMap { it }
                    .distinctBy(idSelector)
                    .sortedByDescending(sortKey)
            }
        )
    }

    // --- STUDY MATERIALS ---

    fun observeStudyMaterials(
        isTeacherOrAdmin: Boolean,
        studentClass: String = "Class 10",
        studentBoard: String = "CBSE"
    ): Flow<List<StudyMaterial>> {
        if (!isTeacherOrAdmin) {
            return observeStudentClassBoardScoped(
                collectionName = "study_materials",
                studentClass = studentClass,
                studentBoard = studentBoard,
                requirePublished = true,
                idSelector = { it.id },
                sortKey = { it.createdAt?.seconds ?: 0L },
                clazz = StudyMaterial::class.java
            )
        }
        return safeSnapshotFlow(
            "study_materials",
            db.collection("study_materials").limit(100).snapshots().map { snap ->
                snap.toObjects(StudyMaterial::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        )
    }

    suspend fun createStudyMaterial(
        title: String,
        description: String,
        chapter: String = "",
        materialType: String,
        className: String,
        board: String,
        subject: String,
        fileUrl: String,
        fileName: String,
        fileSizeLabel: String,
        contentPreview: String,
        teacherName: String,
        published: Boolean = true
    ): Result<Unit> =
        try {
            val uid = requireUserId()
            require(title.trim().length >= 2) { "Material title must be at least 2 characters." }
            val ref = db.collection("study_materials").document()
            val payload = mapOf(
                "title" to title.trim().take(150),
                "description" to description.trim().take(1000),
                "chapter" to chapter.trim().take(120),
                "materialType" to materialType,
                "className" to className,
                "board" to board,
                "subject" to subject,
                "fileUrl" to fileUrl.trim().take(2000),
                "fileName" to fileName.trim().take(200),
                "fileSizeLabel" to fileSizeLabel.trim().take(40),
                "contentPreview" to contentPreview.take(280000),
                "teacherId" to uid,
                "teacherName" to teacherName.trim().ifBlank { "GKC Faculty" }.take(100),
                "published" to published,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            if (published) {
                val category = if (materialType.equals("PDF", ignoreCase = true)) "PDF_NOTE" else "STUDY_MATERIAL"
                notifyMatchingStudentsBestEffort(
                    title = if (category == "PDF_NOTE") "New PDF Note: ${title.trim().take(70)}" else "New Study Material: ${title.trim().take(65)}",
                    body = "$subject • $className ($board) uploaded by ${teacherName.ifBlank { "GKC Faculty" }}",
                    category = category,
                    targetClass = className,
                    targetBoard = board,
                    relatedId = ref.id,
                    targetRoute = "study",
                    senderName = teacherName.ifBlank { "GKC Faculty" },
                    senderRole = "teacher"
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "study_materials")
            Result.failure(e)
        }

    suspend fun updateStudyMaterial(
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
    ): Result<Unit> =
        try {
            requireUserId()
            require(title.trim().length >= 2) { "Material title must be at least 2 characters." }
            db.collection("study_materials").document(materialId).update(
                mapOf(
                    "title" to title.trim().take(150),
                    "description" to description.trim().take(1000),
                    "chapter" to chapter.trim().take(120),
                    "materialType" to materialType,
                    "className" to className,
                    "board" to board,
                    "subject" to subject,
                    "fileUrl" to fileUrl.trim().take(2000),
                    "fileName" to fileName.trim().take(200),
                    "fileSizeLabel" to fileSizeLabel.trim().take(40),
                    "contentPreview" to contentPreview.take(280000),
                    "published" to published,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "study_materials/$materialId")
            Result.failure(e)
        }

    suspend fun setStudyMaterialPublished(materialId: String, published: Boolean): Result<Unit> =
        try {
            requireUserId()
            db.collection("study_materials").document(materialId).update(
                mapOf(
                    "published" to published,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "study_materials/$materialId")
            Result.failure(e)
        }

    suspend fun deleteStudyMaterial(materialId: String): Result<Unit> =
        try {
            requireUserId()
            db.collection("study_materials").document(materialId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "study_materials/$materialId")
            Result.failure(e)
        }

    // --- HOMEWORK & HOMEWORK SUBMISSIONS ---

    fun observeHomework(
        isTeacherOrAdmin: Boolean,
        studentClass: String = "Class 10",
        studentBoard: String = "CBSE"
    ): Flow<List<Homework>> {
        if (!isTeacherOrAdmin) {
            return observeStudentClassBoardScoped(
                collectionName = "homework",
                studentClass = studentClass,
                studentBoard = studentBoard,
                requirePublished = true,
                idSelector = { it.id },
                sortKey = { it.createdAt?.seconds ?: 0L },
                clazz = Homework::class.java
            )
        }
        return safeSnapshotFlow(
            "homework",
            db.collection("homework").limit(100).snapshots().map { snap ->
                snap.toObjects(Homework::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        )
    }

    suspend fun createHomework(
        title: String,
        description: String,
        className: String,
        board: String,
        subject: String,
        dueDateLabel: String,
        attachmentName: String,
        attachmentUrl: String,
        teacherName: String,
        published: Boolean = true
    ): Result<Unit> =
        try {
            val uid = requireUserId()
            require(title.trim().length >= 2) { "Homework title is required." }
            require(description.trim().length >= 2) { "Homework instructions are required." }
            val hwRef = db.collection("homework").document()
            hwRef.set(
                mapOf(
                    "title" to title.trim().take(150),
                    "description" to description.trim().take(2000),
                    "className" to className,
                    "board" to board,
                    "subject" to subject,
                    "dueDateLabel" to dueDateLabel.trim().ifBlank { "Next Class" }.take(60),
                    "attachmentName" to attachmentName.trim().take(200),
                    "attachmentUrl" to attachmentUrl.trim().take(2000),
                    "teacherId" to uid,
                    "teacherName" to teacherName.trim().ifBlank { "GKC Faculty" }.take(100),
                    "published" to published,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (published) {
                notifyMatchingStudentsBestEffort(
                    title = "New Homework: ${title.trim().take(70)}",
                    body = "$subject • Due ${dueDateLabel.ifBlank { "Next Class" }} ($className • $board)",
                    category = "HOMEWORK",
                    targetClass = className,
                    targetBoard = board,
                    relatedId = hwRef.id,
                    targetRoute = "homework",
                    senderName = teacherName.ifBlank { "GKC Faculty" },
                    senderRole = "teacher"
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "homework")
            Result.failure(e)
        }

    suspend fun setHomeworkPublished(homeworkId: String, published: Boolean): Result<Unit> =
        try {
            requireUserId()
            db.collection("homework").document(homeworkId).update(
                mapOf(
                    "published" to published,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "homework/$homeworkId")
            Result.failure(e)
        }

    suspend fun deleteHomework(homeworkId: String): Result<Unit> =
        try {
            requireUserId()
            db.collection("homework").document(homeworkId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "homework/$homeworkId")
            Result.failure(e)
        }

    fun observeHomeworkSubmissions(uid: String, isTeacherOrAdmin: Boolean): Flow<List<HomeworkSubmission>> {
        val query = if (isTeacherOrAdmin) {
            db.collection("homework_submissions").limit(100)
        } else {
            db.collection("homework_submissions").whereEqualTo("studentId", uid).limit(100)
        }
        return safeSnapshotFlow(
            "homework_submissions",
            query.snapshots().map { snap ->
                snap.toObjects(HomeworkSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        )
    }

    suspend fun submitHomework(
        homework: Homework,
        studentName: String,
        className: String,
        board: String,
        answerText: String,
        attachmentName: String = "",
        attachmentUrl: String = ""
    ): Result<Unit> =
        try {
            val uid = requireUserId()
            require(answerText.trim().isNotEmpty()) { "Please write your homework answer or note." }
            val subRef = db.collection("homework_submissions").document()
            subRef.set(
                mapOf(
                    "homeworkId" to homework.id,
                    "homeworkTitle" to homework.title,
                    "studentId" to uid,
                    "studentName" to studentName.ifBlank { "Student" }.take(100),
                    "className" to className,
                    "board" to board,
                    "answerText" to answerText.trim().take(5000),
                    "attachmentName" to attachmentName.take(200),
                    "attachmentUrl" to attachmentUrl.take(2000),
                    "status" to "SUBMITTED",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            notifyActiveTeachersBestEffort(
                title = "Homework Submitted",
                body = "${studentName.ifBlank { "Student" }} submitted \"${homework.title.take(60)}\" ($className).",
                category = "SUBMISSION",
                relatedId = subRef.id,
                targetRoute = "homework",
                senderName = studentName.ifBlank { "Student" },
                senderRole = "student"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "homework_submissions")
            Result.failure(e)
        }

    suspend fun reviewHomeworkSubmission(
        submissionId: String,
        feedback: String,
        reviewerName: String
    ): Result<Unit> =
        try {
            requireUserId()
            db.collection("homework_submissions").document(submissionId).update(
                mapOf(
                    "status" to "REVIEWED",
                    "teacherFeedback" to feedback.trim().take(1000),
                    "reviewedBy" to reviewerName.trim().ifBlank { "Faculty" }.take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "homework_submissions/$submissionId")
            Result.failure(e)
        }

    // --- ASSIGNMENTS & SUBMISSIONS ---

    fun observeAssignments(
        isTeacherOrAdmin: Boolean = true,
        studentClass: String = "Class 10",
        studentBoard: String = "CBSE"
    ): Flow<List<Assignment>> {
        if (!isTeacherOrAdmin) {
            return observeStudentClassBoardScoped(
                collectionName = "assignments",
                studentClass = studentClass,
                studentBoard = studentBoard,
                requirePublished = true,
                idSelector = { it.id },
                sortKey = { it.createdAt?.seconds ?: 0L },
                clazz = Assignment::class.java
            )
        }
        return safeSnapshotFlow(
            "assignments",
            db.collection("assignments").limit(100).snapshots().map { snap ->
                snap.toObjects(Assignment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        )
    }

    suspend fun createAssignment(
        title: String,
        description: String,
        className: String,
        board: String,
        subject: String,
        dueDateLabel: String,
        maxMarks: Long,
        teacherName: String,
        attachmentName: String = "",
        attachmentUrl: String = "",
        published: Boolean = true
    ): Result<Unit> =
        try {
            val uid = requireUserId()
            require(title.trim().length >= 2) { "Assignment title is required." }
            require(description.trim().length >= 2) { "Assignment instructions are required." }
            val ref = db.collection("assignments").document()
            ref.set(
                mapOf(
                    "title" to title.trim().take(150),
                    "description" to description.trim().take(2000),
                    "className" to className,
                    "board" to board,
                    "subject" to subject,
                    "dueDateLabel" to dueDateLabel.trim().ifBlank { "Next Class" }.take(60),
                    "maxMarks" to maxMarks.coerceIn(1L, 1000L),
                    "attachmentName" to attachmentName.trim().take(200),
                    "attachmentUrl" to attachmentUrl.trim().take(2000),
                    "teacherId" to uid,
                    "teacherName" to teacherName.trim().ifBlank { "GKC Faculty" }.take(100),
                    "published" to published,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (published) {
                notifyMatchingStudentsBestEffort(
                    title = "New Assignment: ${title.trim().take(65)}",
                    body = "$subject • Due ${dueDateLabel.ifBlank { "Next Class" }} • Max $maxMarks marks",
                    category = "ASSIGNMENT",
                    targetClass = className,
                    targetBoard = board,
                    relatedId = ref.id,
                    targetRoute = "homework",
                    senderName = teacherName.ifBlank { "GKC Faculty" },
                    senderRole = "teacher"
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "assignments")
            Result.failure(e)
        }

    suspend fun setAssignmentPublished(assignmentId: String, published: Boolean): Result<Unit> =
        try {
            requireUserId()
            db.collection("assignments").document(assignmentId).update(
                mapOf(
                    "published" to published,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "assignments/$assignmentId")
            Result.failure(e)
        }

    suspend fun deleteAssignment(assignmentId: String): Result<Unit> =
        try {
            requireUserId()
            db.collection("assignments").document(assignmentId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "assignments/$assignmentId")
            Result.failure(e)
        }

    fun observeSubmissions(uid: String, isTeacherOrAdmin: Boolean): Flow<List<Submission>> {
        val query = if (isTeacherOrAdmin) {
            db.collection("submissions").limit(100)
        } else {
            db.collection("submissions").whereEqualTo("studentId", uid).limit(100)
        }
        return safeSnapshotFlow(
            "submissions",
            query.snapshots().map { snap ->
                snap.toObjects(Submission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        )
    }

    suspend fun submitAssignment(
        assignment: Assignment,
        studentName: String,
        className: String,
        answerText: String,
        attachmentName: String = "",
        attachmentUrl: String = ""
    ): Result<Unit> =
        try {
            val uid = requireUserId()
            require(answerText.trim().isNotEmpty()) { "Please write your answer before submitting." }
            val ref = db.collection("submissions").document()
            val payload = mapOf(
                "assignmentId" to assignment.id,
                "assignmentTitle" to assignment.title,
                "studentId" to uid,
                "studentName" to studentName.ifBlank { "Student" }.take(100),
                "className" to className,
                "answerText" to answerText.trim().take(5000),
                "attachmentName" to attachmentName.take(200),
                "attachmentUrl" to attachmentUrl.take(2000),
                "status" to "SUBMITTED",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            ref.set(payload).await()
            notifyActiveTeachersBestEffort(
                title = "Assignment Submitted",
                body = "${studentName.ifBlank { "Student" }} submitted \"${assignment.title.take(60)}\" ($className).",
                category = "SUBMISSION",
                relatedId = ref.id,
                targetRoute = "homework",
                senderName = studentName.ifBlank { "Student" },
                senderRole = "student"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "submissions")
            Result.failure(e)
        }

    suspend fun gradeSubmission(
        submissionId: String,
        marksObtained: Long,
        feedback: String,
        graderName: String
    ): Result<Unit> =
        try {
            requireUserId()
            db.collection("submissions").document(submissionId).update(
                mapOf(
                    "status" to "GRADED",
                    "marksObtained" to marksObtained.coerceIn(0L, 1000L),
                    "teacherFeedback" to feedback.trim().take(1000),
                    "gradedBy" to graderName.trim().ifBlank { "Faculty" }.take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "submissions/$submissionId")
            Result.failure(e)
        }

    // --- EXAMINATIONS & RESULTS ---

    fun observeExaminations(
        isTeacherOrAdmin: Boolean,
        studentClass: String = "Class 10",
        studentBoard: String = "CBSE"
    ): Flow<List<Examination>> {
        if (!isTeacherOrAdmin) {
            return observeStudentClassBoardScoped(
                collectionName = "examinations",
                studentClass = studentClass,
                studentBoard = studentBoard,
                requirePublished = true,
                idSelector = { it.id },
                sortKey = { it.createdAt?.seconds ?: 0L },
                clazz = Examination::class.java
            )
        }
        return safeSnapshotFlow(
            "examinations",
            db.collection("examinations").limit(50).snapshots().map { snap ->
                snap.toObjects(Examination::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        )
    }

    suspend fun createExamination(
        title: String,
        subject: String,
        className: String,
        board: String,
        durationMinutes: Long,
        questions: List<ExamQuestion>,
        teacherName: String,
        published: Boolean = true,
        resultsPublished: Boolean = true
    ): Result<Unit> =
        try {
            val uid = requireUserId()
            require(title.trim().length >= 2) { "Exam title is required." }
            require(questions.isNotEmpty() && questions.size <= 25) { "Include 1 to 25 questions." }
            val totalMarks = questions.sumOf { it.marks.coerceAtLeast(1L) }
            val questionMaps = questions.map { q ->
                mapOf(
                    "question" to q.question.trim(),
                    "options" to q.options.take(4),
                    "correctIndex" to q.correctIndex,
                    "marks" to q.marks.coerceAtLeast(1L)
                )
            }
            val ref = db.collection("examinations").document()
            ref.set(
                mapOf(
                    "title" to title.trim().take(150),
                    "subject" to subject,
                    "className" to className,
                    "board" to board,
                    "durationMinutes" to durationMinutes.coerceIn(1L, 300L),
                    "totalMarks" to totalMarks,
                    "questions" to questionMaps,
                    "teacherId" to uid,
                    "teacherName" to teacherName.trim().ifBlank { "GKC Faculty" }.take(100),
                    "published" to published,
                    "closed" to false,
                    "resultsPublished" to resultsPublished,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (published) {
                notifyMatchingStudentsBestEffort(
                    title = "New Examination: ${title.trim().take(65)}",
                    body = "$subject • $durationMinutes min • $totalMarks marks ($className • $board)",
                    category = "EXAM",
                    targetClass = className,
                    targetBoard = board,
                    relatedId = ref.id,
                    targetRoute = "results",
                    senderName = teacherName.ifBlank { "GKC Faculty" },
                    senderRole = "teacher"
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "examinations")
            Result.failure(e)
        }

    suspend fun setExaminationStatus(
        examId: String,
        published: Boolean,
        closed: Boolean,
        resultsPublished: Boolean
    ): Result<Unit> =
        try {
            val uid = requireUserId()
            val examRef = db.collection("examinations").document(examId)
            val beforeSnap = examRef.get().await()
            val wasResultsPublished = beforeSnap.getBoolean("resultsPublished") == true
            examRef.update(
                mapOf(
                    "published" to published,
                    "closed" to closed,
                    "resultsPublished" to resultsPublished,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (resultsPublished && !wasResultsPublished) {
                val examTitle = beforeSnap.getString("title").orEmpty().ifBlank { "Examination" }
                val subject = beforeSnap.getString("subject").orEmpty()
                val className = beforeSnap.getString("className").orEmpty().ifBlank { "All" }
                val board = beforeSnap.getString("board").orEmpty().ifBlank { "ALL" }
                val teacherName = beforeSnap.getString("teacherName").orEmpty().ifBlank { "GKC Faculty" }
                val senderRole = if (beforeSnap.getString("teacherId") == uid) "teacher" else "admin"
                notifyMatchingStudentsBestEffort(
                    title = "Test Result Published: ${examTitle.take(70)}",
                    body = listOf(subject, "$className ($board)", "Check your score now")
                        .filter { it.isNotBlank() }
                        .joinToString(" • "),
                    category = "RESULT",
                    targetClass = className,
                    targetBoard = board,
                    relatedId = "${examId}_result",
                    targetRoute = "results",
                    senderName = teacherName,
                    senderRole = senderRole
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "examinations/$examId")
            Result.failure(e)
        }

    suspend fun deleteExamination(examId: String): Result<Unit> =
        try {
            requireUserId()
            db.collection("examinations").document(examId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "examinations/$examId")
            Result.failure(e)
        }

    fun observeExamSubmissions(uid: String, isTeacherOrAdmin: Boolean): Flow<List<ExamSubmission>> {
        val query = if (isTeacherOrAdmin) {
            db.collection("exam_submissions").limit(100)
        } else {
            db.collection("exam_submissions").whereEqualTo("studentId", uid).limit(100)
        }
        return safeSnapshotFlow(
            "exam_submissions",
            query.snapshots().map { snap ->
                snap.toObjects(ExamSubmission::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        )
    }

    fun observeResults(uid: String, isTeacherOrAdmin: Boolean): Flow<List<ExamResult>> {
        val query = if (isTeacherOrAdmin) {
            db.collection("results").limit(100)
        } else {
            db.collection("results").whereEqualTo("studentId", uid).limit(100)
        }
        return safeSnapshotFlow(
            "results",
            query.snapshots().map { snap ->
                snap.toObjects(ExamResult::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        )
    }

    suspend fun submitExamAttempt(
        exam: Examination,
        studentName: String,
        selectedAnswers: Map<Int, Int>
    ): Result<ExamResult> =
        try {
            val uid = requireUserId()
            // Re-fetch authoritative exam document so published/closed flags & questions are verified against backend
            val examSnap = db.collection("examinations").document(exam.id).get().await()
            val freshExam = examSnap.toObject(
                Examination::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: exam
            require(freshExam.published && !freshExam.closed) {
                "This examination is closed or not currently published."
            }

            var earned = 0L
            freshExam.questions.forEachIndexed { idx, q ->
                val chosen = selectedAnswers[idx]
                if (chosen != null && chosen.toLong() == q.correctIndex) {
                    earned += q.marks.coerceAtLeast(1L)
                }
            }
            val total = freshExam.totalMarks.coerceAtLeast(1L)
            val clampedEarned = earned.coerceIn(0L, total)
            val pct = ((clampedEarned * 100L) / total).coerceIn(0L, 100L)
            val remarks = when {
                pct >= 85 -> "Outstanding Performance!"
                pct >= 65 -> "Good Work! Keep practicing."
                else -> "Needs Revision - Ask GKC AI TEACHER for help."
            }

            // Record raw answers in exam_submissions
            db.collection("exam_submissions").document().set(
                mapOf(
                    "examId" to freshExam.id,
                    "examTitle" to freshExam.title,
                    "subject" to freshExam.subject,
                    "className" to freshExam.className,
                    "board" to freshExam.board,
                    "studentId" to uid,
                    "studentName" to studentName.ifBlank { "Student" }.take(100),
                    "selectedAnswers" to selectedAnswers.mapKeys { it.key.toString() }.mapValues { it.value.toLong() },
                    "score" to clampedEarned,
                    "totalMarks" to total,
                    "percentage" to pct,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val ref = db.collection("results").document()
            ref.set(
                mapOf(
                    "examId" to freshExam.id,
                    "examTitle" to freshExam.title,
                    "subject" to freshExam.subject,
                    "className" to freshExam.className,
                    "board" to freshExam.board,
                    "studentId" to uid,
                    "studentName" to studentName.ifBlank { "Student" }.take(100),
                    "score" to clampedEarned,
                    "totalMarks" to total,
                    "percentage" to pct,
                    "remarks" to remarks,
                    "evaluatedBy" to "Auto-Graded",
                    "published" to freshExam.resultsPublished,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(
                ExamResult(
                    id = ref.id,
                    examId = freshExam.id,
                    examTitle = freshExam.title,
                    subject = freshExam.subject,
                    className = freshExam.className,
                    board = freshExam.board,
                    studentId = uid,
                    studentName = studentName,
                    score = clampedEarned,
                    totalMarks = total,
                    percentage = pct,
                    remarks = remarks,
                    evaluatedBy = "Auto-Graded",
                    published = freshExam.resultsPublished
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "results")
            Result.failure(e)
        }

    // --- ANNOUNCEMENTS, NOTIFICATIONS, SETTINGS & CHAT HISTORY ---

    fun observeAnnouncements(
        isTeacherOrAdmin: Boolean = true,
        studentClass: String = "Class 10",
        studentBoard: String = "CBSE"
    ): Flow<List<Announcement>> {
        if (!isTeacherOrAdmin) {
            return observeStudentClassBoardScoped(
                collectionName = "announcements",
                studentClass = studentClass,
                studentBoard = studentBoard,
                requirePublished = true,
                classField = "targetClass",
                boardField = "targetBoard",
                idSelector = { it.id },
                sortKey = { it.createdAt?.seconds ?: 0L },
                clazz = Announcement::class.java
            )
        }
        return safeSnapshotFlow(
            "announcements",
            db.collection("announcements").limit(100).snapshots().map { snap ->
                snap.toObjects(Announcement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        )
    }

    suspend fun publishAnnouncement(
        title: String,
        message: String,
        category: String = "GENERAL",
        targetClass: String,
        targetBoard: String = "ALL",
        priority: String,
        noticeDate: String = "",
        attachmentUrl: String = "",
        attachmentName: String = "",
        published: Boolean = true,
        authorName: String,
        authorRole: String
    ): Result<Unit> =
        try {
            val uid = requireUserId()
            require(title.trim().length >= 2) { "Notice title is required." }
            require(message.trim().length >= 2) { "Notice message is required." }
            val allowedCategories = listOf(
                "GENERAL", "CLASS_NOTICE", "HOLIDAY", "EXAM_NOTICE",
                "HOMEWORK_NOTICE", "ADMISSION", "IMPORTANT", "UPDATE", "NOTICE"
            )
            val cleanCategory = if (category in allowedCategories) category else "GENERAL"
            val cleanRole = if (authorRole == "admin") "admin" else "teacher"
            val cleanAuthor = authorName.trim().ifBlank { "Gyan Kunj Faculty" }.take(100)
            val ref = db.collection("announcements").document()
            ref.set(
                mapOf(
                    "title" to title.trim().take(150),
                    "message" to message.trim().take(2000),
                    "category" to cleanCategory,
                    "targetClass" to targetClass,
                    "targetBoard" to targetBoard,
                    "priority" to if (priority == "URGENT") "URGENT" else "NORMAL",
                    "noticeDate" to noticeDate.trim().take(40),
                    "attachmentUrl" to attachmentUrl.trim().take(1000),
                    "attachmentName" to attachmentName.trim().take(200),
                    "published" to published,
                    "authorId" to uid,
                    "authorName" to cleanAuthor,
                    "authorRole" to cleanRole,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (published) {
                notifyMatchingStudentsBestEffort(
                    title = title.trim().take(100),
                    body = message.trim().take(220),
                    category = cleanCategory,
                    targetClass = targetClass,
                    targetBoard = targetBoard,
                    relatedId = ref.id,
                    targetRoute = "notices",
                    senderName = cleanAuthor,
                    senderRole = cleanRole
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "announcements")
            Result.failure(e)
        }

    suspend fun updateAnnouncement(
        announcementId: String,
        title: String,
        message: String,
        category: String,
        targetClass: String,
        targetBoard: String,
        priority: String,
        noticeDate: String,
        attachmentUrl: String,
        attachmentName: String,
        published: Boolean
    ): Result<Unit> =
        try {
            requireUserId()
            require(title.trim().length >= 2) { "Notice title is required." }
            require(message.trim().length >= 2) { "Notice message is required." }
            val allowedCategories = listOf(
                "GENERAL", "CLASS_NOTICE", "HOLIDAY", "EXAM_NOTICE",
                "HOMEWORK_NOTICE", "ADMISSION", "IMPORTANT", "UPDATE", "NOTICE"
            )
            val cleanCategory = if (category in allowedCategories) category else "GENERAL"
            db.collection("announcements").document(announcementId).update(
                mapOf(
                    "title" to title.trim().take(150),
                    "message" to message.trim().take(2000),
                    "category" to cleanCategory,
                    "targetClass" to targetClass.trim().ifBlank { "All" }.take(30),
                    "targetBoard" to targetBoard.trim().ifBlank { "ALL" }.take(20),
                    "priority" to if (priority == "URGENT") "URGENT" else "NORMAL",
                    "noticeDate" to noticeDate.trim().take(40),
                    "attachmentUrl" to attachmentUrl.trim().take(1000),
                    "attachmentName" to attachmentName.trim().take(200),
                    "published" to published,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "announcements/$announcementId")
            Result.failure(e)
        }

    suspend fun toggleAnnouncementPublished(announcementId: String, published: Boolean): Result<Unit> =
        try {
            requireUserId()
            db.collection("announcements").document(announcementId).update(
                mapOf(
                    "published" to published,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "announcements/$announcementId")
            Result.failure(e)
        }

    suspend fun deleteAnnouncement(announcementId: String): Result<Unit> =
        try {
            requireUserId()
            db.collection("announcements").document(announcementId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "announcements/$announcementId")
            Result.failure(e)
        }

    fun observeNotifications(uid: String): Flow<List<NotificationItem>> =
        safeSnapshotFlow(
            "notifications",
            db.collection("notifications").whereEqualTo("userId", uid).limit(80).snapshots().map { snap ->
                snap.toObjects(NotificationItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        )

    fun observeNotificationHistory(): Flow<List<NotificationHistoryRecord>> =
        safeSnapshotFlow(
            "notification_history",
            db.collection("notification_history").limit(80).snapshots().map { snap ->
                snap.toObjects(NotificationHistoryRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        )

    suspend fun createSelfNotification(title: String, body: String, category: String = "INFO"): Result<Unit> =
        try {
            val uid = requireUserId()
            db.collection("notifications").document().set(
                mapOf(
                    "userId" to uid,
                    "title" to title.take(150),
                    "body" to body.take(500),
                    "category" to category.take(40),
                    "targetRoute" to GkcNotificationHelper.routeForCategory(category),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "notifications")
            Result.failure(e)
        }

    suspend fun sendTargetedNotification(
        title: String,
        message: String,
        category: String,
        targetAudience: String,
        targetClass: String,
        targetBoard: String,
        relatedId: String = "",
        targetRoute: String = "",
        senderName: String,
        senderRole: String
    ): Result<Int> =
        try {
            val uid = requireUserId()
            require(title.trim().length >= 2) { "Notification title is required." }
            require(message.trim().length >= 2) { "Notification message is required." }
            val cleanRole = if (senderRole == "admin") "admin" else "teacher"
            val cleanSender = senderName.trim().ifBlank { "GKC Faculty" }.take(100)
            val cleanRoute = targetRoute.ifBlank { GkcNotificationHelper.routeForCategory(category) }
            val cleanAudience = when (targetAudience) {
                "ALL_STUDENTS", "CLASS", "TEACHERS_ADMINS", "ANNOUNCEMENT" -> targetAudience
                else -> "CLASS"
            }

            val recipientIds = linkedSetOf<String>()
            when (cleanAudience) {
                "TEACHERS_ADMINS" -> {
                    val teachers = db.collection("teachers").get().await()
                    teachers.documents.filter { it.getBoolean("active") != false }.forEach {
                        recipientIds.add(it.id)
                    }
                }
                else -> {
                    val studentsQuery = if (cleanAudience == "CLASS" && !targetClass.equals("All", ignoreCase = true) && targetClass.isNotBlank()) {
                        db.collection("students").whereEqualTo("className", targetClass).limit(200)
                    } else {
                        db.collection("students").limit(200)
                    }
                    val students = studentsQuery.get().await()
                        .toObjects(StudentProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    students.filter { s ->
                        val classOk = cleanAudience == "ALL_STUDENTS" || targetClass == "All" || s.className.equals(targetClass, ignoreCase = true)
                        val boardOk = targetBoard == "ALL" || targetBoard == "BOTH" || s.board.equals(targetBoard, ignoreCase = true)
                        classOk && boardOk
                    }.forEach { s ->
                        if (s.userId.isNotBlank()) recipientIds.add(s.userId)
                    }
                }
            }

            val dedupSeed = "${title.trim()}|${message.trim()}|$targetClass|$targetBoard".hashCode().toUInt()
            var written = 0
            for (recipientId in recipientIds) {
                val docId = "n_${recipientId.take(24)}_${dedupSeed}"
                val ref = db.collection("notifications").document(docId)
                if (!ref.get().await().exists()) {
                    ref.set(
                        mapOf(
                            "userId" to recipientId,
                            "title" to title.trim().take(150),
                            "body" to message.trim().take(500),
                            "category" to category.take(40),
                            "targetAudience" to cleanAudience,
                            "targetClass" to targetClass.take(30),
                            "targetBoard" to targetBoard.take(20),
                            "relatedId" to relatedId.take(128),
                            "targetRoute" to cleanRoute.take(60),
                            "senderId" to uid,
                            "senderName" to cleanSender,
                            "senderRole" to cleanRole,
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                    written++
                }
            }

            db.collection("notification_history").document().set(
                mapOf(
                    "title" to title.trim().take(150),
                    "message" to message.trim().take(1000),
                    "category" to category.take(40),
                    "targetAudience" to cleanAudience,
                    "targetClass" to targetClass.ifBlank { "All" }.take(30),
                    "targetBoard" to targetBoard.ifBlank { "ALL" }.take(20),
                    "relatedId" to relatedId.take(128),
                    "targetRoute" to cleanRoute.take(60),
                    "recipientCount" to written.toLong(),
                    "sentBy" to uid,
                    "sentByName" to cleanSender,
                    "sentByRole" to cleanRole,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(written)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "notification_history")
            Result.failure(e)
        }

    private suspend fun notifyMatchingStudentsBestEffort(
        title: String,
        body: String,
        category: String,
        targetClass: String,
        targetBoard: String,
        relatedId: String,
        targetRoute: String,
        senderName: String,
        senderRole: String
    ) {
        try {
            val uid = auth.currentUser?.uid ?: return
            val studentsQuery = if (!targetClass.equals("All", ignoreCase = true) && targetClass.isNotBlank()) {
                db.collection("students").whereEqualTo("className", targetClass).limit(150)
            } else {
                db.collection("students").limit(150)
            }
            val students = studentsQuery.get().await()
                .toObjects(StudentProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            val matching = students.filter { s ->
                val classOk = targetClass.equals("All", ignoreCase = true) || s.className.equals(targetClass, ignoreCase = true)
                val boardOk = targetBoard.equals("ALL", ignoreCase = true) || targetBoard.equals("BOTH", ignoreCase = true) || s.board.equals(targetBoard, ignoreCase = true)
                classOk && boardOk && s.userId.isNotBlank()
            }
            val cleanRole = if (senderRole == "admin") "admin" else "teacher"
            for (student in matching) {
                val docId = "auto_${student.userId.take(20)}_${relatedId.take(24)}_${category.take(10)}"
                val ref = db.collection("notifications").document(docId)
                if (!ref.get().await().exists()) {
                    ref.set(
                        mapOf(
                            "userId" to student.userId,
                            "title" to title.take(150),
                            "body" to body.take(500),
                            "category" to category.take(40),
                            "targetAudience" to if (targetClass == "All") "ALL_STUDENTS" else "CLASS",
                            "targetClass" to targetClass.take(30),
                            "targetBoard" to targetBoard.take(20),
                            "relatedId" to relatedId.take(128),
                            "targetRoute" to targetRoute.take(60),
                            "senderId" to uid,
                            "senderName" to senderName.take(100),
                            "senderRole" to cleanRole,
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            db.collection("notification_history").document().set(
                mapOf(
                    "title" to title.take(150),
                    "message" to body.take(1000),
                    "category" to category.take(40),
                    "targetAudience" to if (targetClass == "All") "ALL_STUDENTS" else "CLASS",
                    "targetClass" to targetClass.ifBlank { "All" }.take(30),
                    "targetBoard" to targetBoard.ifBlank { "ALL" }.take(20),
                    "relatedId" to relatedId.take(128),
                    "targetRoute" to targetRoute.take(60),
                    "recipientCount" to matching.size.toLong(),
                    "sentBy" to uid,
                    "sentByName" to senderName.take(100),
                    "sentByRole" to cleanRole,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
            // Auto-notification is best-effort so core academic writes never fail.
        }
    }

    private suspend fun notifyActiveTeachersBestEffort(
        title: String,
        body: String,
        category: String,
        relatedId: String,
        targetRoute: String,
        senderName: String,
        senderRole: String
    ) {
        try {
            val uid = auth.currentUser?.uid ?: return
            val teachers = db.collection("teachers").get().await()
                .documents.filter { it.getBoolean("active") == true }
            for (teacher in teachers) {
                val docId = "evt_${teacher.id.take(20)}_${relatedId.take(24)}_${category.take(10)}"
                val ref = db.collection("notifications").document(docId)
                if (!ref.get().await().exists()) {
                    ref.set(
                        mapOf(
                            "userId" to teacher.id,
                            "title" to title.take(150),
                            "body" to body.take(500),
                            "category" to category.take(40),
                            "targetAudience" to "TEACHERS_ADMINS",
                            "targetClass" to "All",
                            "targetBoard" to "ALL",
                            "relatedId" to relatedId.take(128),
                            "targetRoute" to targetRoute.take(60),
                            "senderId" to uid,
                            "senderName" to senderName.take(100),
                            "senderRole" to senderRole.take(30),
                            "read" to false,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
        } catch (_: Exception) {
            // Best-effort so student flows never fail if rules or connectivity block fan-out.
        }
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> =
        try {
            requireUserId()
            db.collection("notifications").document(notificationId).update(
                mapOf(
                    "read" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "notifications/$notificationId")
            Result.failure(e)
        }

    suspend fun markAllNotificationsRead(notificationIds: List<String>): Result<Unit> =
        try {
            requireUserId()
            for (id in notificationIds.take(100)) {
                db.collection("notifications").document(id).update(
                    mapOf(
                        "read" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "notifications")
            Result.failure(e)
        }

    // --- ADMISSION ENQUIRIES (PHASE 5) ---

    fun observeAdmissionEnquiries(uid: String, isTeacherOrAdmin: Boolean): Flow<List<AdmissionEnquiry>> {
        val query = if (isTeacherOrAdmin) {
            db.collection("admission_enquiries").limit(100)
        } else {
            db.collection("admission_enquiries").whereEqualTo("userId", uid).limit(50)
        }
        return safeSnapshotFlow(
            "admission_enquiries",
            query.snapshots().map { snap ->
                snap.toObjects(AdmissionEnquiry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        )
    }

    suspend fun submitAdmissionEnquiry(
        studentName: String,
        parentName: String,
        contactNumber: String,
        className: String,
        board: String,
        message: String
    ): Result<Unit> =
        try {
            val uid = requireUserId()
            require(studentName.trim().length >= 2) { "Student name must be at least 2 characters." }
            require(contactNumber.trim().length >= 6) { "Please enter a valid contact number." }
            val ref = db.collection("admission_enquiries").document()
            ref.set(
                mapOf(
                    "userId" to uid,
                    "studentName" to studentName.trim().take(100),
                    "parentName" to parentName.trim().take(100),
                    "contactNumber" to contactNumber.trim().take(25),
                    "className" to className.trim().ifBlank { "Class 10" }.take(30),
                    "board" to if (board == "BSEB") "BSEB" else "CBSE",
                    "message" to message.trim().take(1000),
                    "status" to "NEW",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "admission_enquiries")
            Result.failure(e)
        }

    suspend fun updateAdmissionEnquiryStatus(enquiryId: String, status: String): Result<Unit> =
        try {
            requireUserId()
            val cleanStatus = when (status) {
                "NEW", "CONTACTED", "ENROLLED" -> status
                else -> "CONTACTED"
            }
            db.collection("admission_enquiries").document(enquiryId).update(
                mapOf(
                    "status" to cleanStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "admission_enquiries/$enquiryId")
            Result.failure(e)
        }

    fun observeAppSettings(): Flow<AppSetting> =
        safeSnapshotFlow(
            "app_settings/main",
            db.collection("app_settings").document("main").snapshots().map { snap ->
                if (snap.exists()) {
                    snap.toObject(AppSetting::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: AppSetting()
                } else {
                    AppSetting()
                }
            }
        )

    suspend fun saveAppSettings(
        instituteName: String,
        tagline: String,
        address: String,
        contactPhone: String,
        contactEmail: String,
        weeklyTestSchedule: String,
        officeHours: String = "Mon–Sat, 7:00 AM – 7:00 PM",
        locationVerified: Boolean = false,
        admissionOpen: Boolean = true,
        defaultLanguage: String,
        appName: String = CoachingCatalog.APP_BRAND,
        logoUrl: String = "",
        aboutText: String = "",
        admissionInfo: String = "",
        importantNotice: String = ""
    ): Result<Unit> =
        try {
            val uid = requireUserId()
            val ref = db.collection("app_settings").document("main")
            val exists = ref.get().await().exists()
            val payload = mapOf(
                "instituteName" to instituteName.trim().take(120),
                "appName" to appName.trim().ifBlank { CoachingCatalog.APP_BRAND }.take(80),
                "logoUrl" to logoUrl.trim().take(1000),
                "tagline" to tagline.trim().take(200),
                "address" to address.trim().take(300),
                "contactPhone" to contactPhone.trim().take(30),
                "contactEmail" to contactEmail.trim().take(160),
                "weeklyTestSchedule" to weeklyTestSchedule.trim().take(200),
                "officeHours" to officeHours.trim().take(120),
                "aboutText" to aboutText.trim().take(2000),
                "admissionInfo" to admissionInfo.trim().take(1000),
                "importantNotice" to importantNotice.trim().take(1000),
                "locationVerified" to locationVerified,
                "admissionOpen" to admissionOpen,
                "defaultLanguage" to if (defaultLanguage == "hi") "hi" else "en",
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!exists) {
                ref.set(payload + ("createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                ref.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "app_settings/main")
            Result.failure(e)
        }

    fun observeAdminActivityLogs(): Flow<List<AdminActivityLog>> =
        safeSnapshotFlow(
            "admin_activity_logs",
            db.collection("admin_activity_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(100)
                .snapshots()
                .map { snap ->
                    snap.toObjects(AdminActivityLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
        )

    suspend fun logAdminActionBestEffort(
        actionType: String,
        targetType: String,
        targetId: String,
        summary: String,
        actorName: String
    ) {
        try {
            val uid = auth.currentUser?.uid ?: return
            db.collection("admin_activity_logs").document().set(
                mapOf(
                    "actionType" to actionType.trim().ifBlank { "ADMIN_ACTION" }.take(60),
                    "targetType" to targetType.trim().ifBlank { "SYSTEM" }.take(60),
                    "targetId" to targetId.trim().take(128),
                    "summary" to summary.trim().ifBlank { "Admin action recorded" }.take(500),
                    "actorUid" to uid,
                    "actorName" to actorName.trim().ifBlank { "GKC Admin" }.take(100),
                    "actorRole" to "admin",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        } catch (_: Exception) {
            // Audit log write is best-effort so valid primary operations don't surface secondary failures.
        }
    }

    suspend fun syncFcmToken(
        context: Context,
        role: String,
        className: String,
        board: String
    ): Result<String> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        return GkcNotificationHelper.syncFcmTokenSafely(context, db, uid, role, className, board)
    }

    fun observeChatHistory(uid: String): Flow<List<ChatMessageRecord>> =
        safeSnapshotFlow(
            "chat_history",
            db.collection("chat_history").whereEqualTo("userId", uid).limit(150).snapshots().map { snap ->
                snap.toObjects(ChatMessageRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
            }
        )

    suspend fun saveChatMessage(
        sessionId: String,
        sender: String,
        text: String,
        language: String,
        attachmentLabel: String = ""
    ): Result<Unit> =
        try {
            val uid = requireUserId()
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "sessionId" to sessionId.take(100),
                "sender" to if (sender == "assistant") "assistant" else "user",
                "text" to text.take(15000),
                "language" to if (language == "hi") "hi" else "en",
                "attachmentLabel" to attachmentLabel.takeIf { it.isNotBlank() }?.take(200),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            @Suppress("UNCHECKED_CAST")
            db.collection("chat_history").document().set(payload as Map<String, Any>).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "chat_history")
            Result.failure(e)
        }

    suspend fun clearSessionChatHistory(uid: String, sessionId: String): Result<Unit> =
        try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "User mismatch" }
            val docs = db.collection("chat_history")
                .whereEqualTo("userId", uid)
                .get()
                .await()
            for (doc in docs.documents) {
                if (doc.getString("sessionId") == sessionId || sessionId == "ALL") {
                    doc.reference.delete().await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "chat_history")
            Result.failure(e)
        }

    // --- PHASE 4: GKC AI TEACHER (CONVERSATIONS, MESSAGES, USAGE & CONFIG) ---

    override fun observeAiConfig(): Flow<AiConfig> =
        safeSnapshotFlow(
            "ai_config/main",
            db.collection("ai_config").document("main").snapshots().map { snap ->
                if (snap.exists()) {
                    snap.toObject(AiConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: AiConfig()
                } else {
                    AiConfig()
                }
            }
        )

    suspend fun saveAiConfig(
        enabled: Boolean,
        disabledClasses: List<String>,
        activeModel: String,
        fallbackModel: String,
        dailyLimitPerUser: Long,
        allowImageInput: Boolean,
        allowPdfInput: Boolean
    ): Result<Unit> =
        try {
            val uid = requireUserId()
            val allowedModels = CoachingCatalog.supportedAiModels.map { it.first }
            val cleanPrimary = if (activeModel in allowedModels) activeModel else "gemini-4-hydrogen"
            val cleanFallback = if (fallbackModel in allowedModels) fallbackModel else "gemini-3.5-flash-lite"
            val cleanDisabled = disabledClasses.filter { it.isNotBlank() }.distinct().take(15)
            val cleanLimit = dailyLimitPerUser.coerceIn(1L, 500L)

            val ref = db.collection("ai_config").document("main")
            val exists = ref.get().await().exists()
            val payload = mapOf(
                "enabled" to enabled,
                "disabledClasses" to cleanDisabled,
                "activeModel" to cleanPrimary,
                "fallbackModel" to cleanFallback,
                "dailyLimitPerUser" to cleanLimit,
                "allowImageInput" to allowImageInput,
                "allowPdfInput" to allowPdfInput,
                "updatedBy" to uid,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!exists) {
                ref.set(payload + ("createdAt" to FieldValue.serverTimestamp())).await()
            } else {
                ref.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "ai_config/main")
            Result.failure(e)
        }

    suspend fun updateAiDisabledClasses(disabledClasses: List<String>): Result<Unit> =
        try {
            val uid = requireUserId()
            val cleanDisabled = disabledClasses.filter { it.isNotBlank() }.distinct().take(15)
            val ref = db.collection("ai_config").document("main")
            val exists = ref.get().await().exists()
            if (!exists) {
                ref.set(
                    mapOf(
                        "enabled" to true,
                        "disabledClasses" to cleanDisabled,
                        "activeModel" to "gemini-4-hydrogen",
                        "fallbackModel" to "gemini-3.5-flash-lite",
                        "dailyLimitPerUser" to 30L,
                        "allowImageInput" to true,
                        "allowPdfInput" to true,
                        "updatedBy" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "disabledClasses" to cleanDisabled,
                        "updatedBy" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "ai_config/main")
            Result.failure(e)
        }

    override fun observeMyAiUsageToday(uid: String, dateKey: String): Flow<AiUsage?> =
        safeSnapshotFlow(
            "ai_usage/${uid}_$dateKey",
            db.collection("ai_usage").document("${uid}_$dateKey").snapshots().map { snap ->
                if (snap.exists()) {
                    snap.toObject(AiUsage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
            }
        )

    fun observeAllAiUsage(): Flow<List<AiUsage>> =
        safeSnapshotFlow(
            "ai_usage",
            db.collection("ai_usage").limit(200).snapshots().map { snap ->
                snap.toObjects(AiUsage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
        )

    override suspend fun recordAiUsage(
        dateKey: String,
        userName: String,
        className: String,
        board: String,
        hasAttachment: Boolean,
        modelUsed: String
    ): Result<AiUsage> =
        try {
            val uid = requireUserId()
            val usageId = "${uid}_$dateKey"
            val docRef = db.collection("ai_usage").document(usageId)
            val snap = docRef.get().await()
            val cleanClass = className.ifBlank { "All" }.take(30)
            val cleanBoard = board.ifBlank { "ALL" }.take(20)
            val cleanName = userName.ifBlank { "Learner" }.take(100)
            val cleanModel = modelUsed.take(80)

            val updatedCount: Long
            val updatedAttach: Long
            if (!snap.exists()) {
                updatedCount = 1L
                updatedAttach = if (hasAttachment) 1L else 0L
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "userName" to cleanName,
                        "className" to cleanClass,
                        "board" to cleanBoard,
                        "dateKey" to dateKey,
                        "requestCount" to updatedCount,
                        "attachmentCount" to updatedAttach,
                        "lastModelUsed" to cleanModel,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val existing = snap.toObject(AiUsage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                updatedCount = (existing?.requestCount ?: 0L) + 1L
                updatedAttach = (existing?.attachmentCount ?: 0L) + if (hasAttachment) 1L else 0L
                docRef.update(
                    mapOf(
                        "userName" to cleanName,
                        "className" to cleanClass,
                        "board" to cleanBoard,
                        "requestCount" to updatedCount,
                        "attachmentCount" to updatedAttach,
                        "lastModelUsed" to cleanModel,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(
                AiUsage(
                    id = usageId,
                    userId = uid,
                    userName = cleanName,
                    className = cleanClass,
                    board = cleanBoard,
                    dateKey = dateKey,
                    requestCount = updatedCount,
                    attachmentCount = updatedAttach,
                    lastModelUsed = cleanModel
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "ai_usage")
            Result.failure(e)
        }

    override fun observeAiConversations(uid: String): Flow<List<AiConversation>> =
        safeSnapshotFlow(
            "ai_conversations",
            db.collection("ai_conversations").whereEqualTo("userId", uid).limit(60).snapshots().map { snap ->
                snap.toObjects(AiConversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }
        )

    override fun observeAiMessages(uid: String): Flow<List<AiMessage>> =
        safeSnapshotFlow(
            "ai_messages",
            db.collection("ai_messages").whereEqualTo("userId", uid).limit(250).snapshots().map { snap ->
                snap.toObjects(AiMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
            }
        )

    override suspend fun upsertAiConversation(
        conversationId: String,
        title: String,
        className: String,
        board: String,
        language: String,
        messageCount: Long,
        lastMessagePreview: String
    ): Result<Unit> =
        try {
            val uid = requireUserId()
            val ref = db.collection("ai_conversations").document(conversationId)
            val exists = ref.get().await().exists()
            val cleanLang = if (language == "hi") "hi" else "en"
            val cleanTitle = title.trim().ifBlank { "Learning Session" }.take(160)
            val cleanPreview = lastMessagePreview.trim().take(300)
            if (!exists) {
                ref.set(
                    mapOf(
                        "conversationId" to conversationId,
                        "userId" to uid,
                        "title" to cleanTitle,
                        "className" to className.take(30),
                        "board" to board.take(20),
                        "language" to cleanLang,
                        "messageCount" to messageCount.coerceIn(0L, 5000L),
                        "lastMessagePreview" to cleanPreview,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "title" to cleanTitle,
                        "language" to cleanLang,
                        "messageCount" to messageCount.coerceIn(0L, 5000L),
                        "lastMessagePreview" to cleanPreview,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "ai_conversations/$conversationId")
            Result.failure(e)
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
    ): Result<String> =
        try {
            val uid = requireUserId()
            val cleanType = if (attachmentType in listOf("NONE", "IMAGE", "PDF", "DOCUMENT", "AUDIO")) attachmentType else "NONE"
            val cleanStatus = if (status in listOf("COMPLETED", "ERROR", "PENDING")) status else "COMPLETED"
            val ref = if (!messageId.isNullOrBlank()) {
                db.collection("ai_messages").document(messageId)
            } else {
                db.collection("ai_messages").document()
            }
            ref.set(
                mapOf(
                    "conversationId" to conversationId.take(100),
                    "userId" to uid,
                    "sender" to if (sender == "assistant") "assistant" else "user",
                    "text" to text.trim().ifBlank { "(empty)" }.take(20000),
                    "attachmentLabel" to attachmentLabel.take(200),
                    "attachmentType" to cleanType,
                    "attachmentSizeKb" to attachmentSizeKb.coerceIn(0L, 25000L),
                    "language" to if (language == "hi") "hi" else "en",
                    "modelUsed" to modelUsed.take(80),
                    "status" to cleanStatus,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "ai_messages")
            Result.failure(e)
        }

    override suspend fun updateAiMessage(
        messageId: String,
        text: String,
        status: String,
        modelUsed: String
    ): Result<Unit> =
        try {
            requireUserId()
            val cleanStatus = if (status in listOf("COMPLETED", "ERROR", "PENDING")) status else "COMPLETED"
            db.collection("ai_messages").document(messageId).update(
                mapOf(
                    "text" to text.trim().ifBlank { "(empty)" }.take(20000),
                    "status" to cleanStatus,
                    "modelUsed" to modelUsed.take(80),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "ai_messages/$messageId")
            Result.failure(e)
        }

    override suspend fun deleteAiConversation(uid: String, conversationId: String): Result<Unit> =
        try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "User mismatch" }
            val msgs = db.collection("ai_messages")
                .whereEqualTo("userId", uid)
                .get()
                .await()
            for (doc in msgs.documents) {
                if (doc.getString("conversationId") == conversationId) {
                    doc.reference.delete().await()
                }
            }
            val convRef = db.collection("ai_conversations").document(conversationId)
            if (convRef.get().await().exists()) {
                convRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "ai_conversations/$conversationId")
            Result.failure(e)
        }

    override suspend fun clearAllAiConversations(uid: String): Result<Unit> =
        try {
            val currentUid = requireUserId()
            check(currentUid == uid) { "User mismatch" }
            val msgs = db.collection("ai_messages").whereEqualTo("userId", uid).get().await()
            for (doc in msgs.documents) {
                doc.reference.delete().await()
            }
            val convs = db.collection("ai_conversations").whereEqualTo("userId", uid).get().await()
            for (doc in convs.documents) {
                doc.reference.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "ai_conversations")
            Result.failure(e)
        }

    companion object {
        const val STUDENTS_PAGE_SIZE = 25
    }
}
