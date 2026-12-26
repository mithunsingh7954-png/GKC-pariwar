package com.example.data

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.concurrent.ConcurrentHashMap

object GkcNotificationHelper {
    const val CHANNEL_ID = "gkc_pariwar_updates"
    const val CHANNEL_NAME = "GKC Pariwar Updates"
    const val EXTRA_TARGET_ROUTE = "gkc_target_route"
    const val EXTRA_RELATED_ID = "gkc_related_id"
    const val EXTRA_CATEGORY = "gkc_notification_category"

    private val displayedKeys = ConcurrentHashMap.newKeySet<String>()

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (manager.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    CHANNEL_NAME,
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Study materials, homework, exams, results, and coaching notices from Gyan Kunj Classes."
                    enableVibration(true)
                }
                manager.createNotificationChannel(channel)
            }
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun routeForCategory(category: String): String {
        return when (category.uppercase()) {
            "STUDY_MATERIAL", "PDF_NOTE", "MATERIAL" -> "study"
            "HOMEWORK", "HOMEWORK_NOTICE", "ASSIGNMENT" -> "homework"
            "EXAM", "EXAM_NOTICE", "RESULT", "RESULTS" -> "results"
            "GENERAL", "HOLIDAY", "ADMISSION", "IMPORTANT", "CLASS_NOTICE", "NOTICE", "UPDATE" -> "notices"
            "SUBMISSION", "REGISTRATION" -> "teacher_students"
            else -> "notifications"
        }
    }

    fun showSystemNotification(
        context: Context,
        dedupKey: String,
        title: String,
        body: String,
        category: String = "INFO",
        targetRoute: String = "",
        relatedId: String = ""
    ): Boolean {
        if (!hasNotificationPermission(context)) {
            Log.d("GkcNotify", "Skipping system notification: POST_NOTIFICATIONS not granted")
            return false
        }
        val cleanKey = dedupKey.ifBlank { "${title}_${body.take(40)}" }
        if (!displayedKeys.add(cleanKey)) {
            return false
        }
        ensureChannel(context)
        val resolvedRoute = targetRoute.ifBlank { routeForCategory(category) }
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_TARGET_ROUTE, resolvedRoute)
            putExtra(EXTRA_RELATED_ID, relatedId)
            putExtra(EXTRA_CATEGORY, category)
        }
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val pendingIntent = PendingIntent.getActivity(
            context,
            cleanKey.hashCode(),
            intent,
            pendingFlags
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title.ifBlank { "GKC Pariwar" })
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(cleanKey.hashCode(), notification)
            true
        }.getOrElse { err ->
            Log.w("GkcNotify", "Could not display system notification: ${err.message}")
            false
        }
    }

    suspend fun syncFcmTokenSafely(
        context: Context,
        db: FirebaseFirestore,
        uid: String,
        role: String,
        className: String,
        board: String
    ): Result<String> {
        if (uid.isBlank()) return Result.failure(IllegalStateException("Not signed in"))
        return try {
            val token = FirebaseMessaging.getInstance().token.await()
            if (token.isBlank()) {
                return Result.failure(IllegalStateException("Received empty FCM token"))
            }
            PreferencesManager(context.applicationContext).saveFcmToken(token)
            val docId = "${uid}_${token.hashCode().toUInt()}"
            val ref = db.collection("notification_tokens").document(docId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "token" to token.take(4096),
                        "role" to role.ifBlank { "student" },
                        "className" to className.ifBlank { "Class 10" }.take(30),
                        "board" to board.ifBlank { "CBSE" }.take(20),
                        "platform" to "android",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "token" to token.take(4096),
                        "role" to role.ifBlank { "student" },
                        "className" to className.ifBlank { "Class 10" }.take(30),
                        "board" to board.ifBlank { "CBSE" }.take(20),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Log.i("GkcNotify", "FCM token registered cleanly for $uid")
            Result.success(token)
        } catch (e: Exception) {
            Log.w("GkcNotify", "FCM token sync skipped/failed (expected if FCM sender not configured yet): ${e.message}")
            Result.failure(e)
        }
    }
}

class GkcMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        Log.i("GkcFCM", "FCM token refreshed")
        val prefs = PreferencesManager(applicationContext)
        serviceScope.launch {
            runCatching { prefs.saveFcmToken(token) }
            val uid = safeFirebaseAuth(applicationContext)?.currentUser?.uid ?: return@launch
            runCatching {
                val dbId = getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                val docId = "${uid}_${token.hashCode().toUInt()}"
                val ref = db.collection("notification_tokens").document(docId)
                val exists = ref.get().await().exists()
                if (!exists) {
                    val userSnap = runCatching { db.collection("users").document(uid).get().await() }.getOrNull()
                    val role = userSnap?.getString("role")?.takeIf { it in listOf("student", "teacher", "admin") } ?: "student"
                    val className = userSnap?.getString("className").orEmpty().ifBlank { "Class 10" }.take(30)
                    val board = userSnap?.getString("board").orEmpty().ifBlank { "CBSE" }.take(20)
                    ref.set(
                        mapOf(
                            "userId" to uid,
                            "token" to token.take(4096),
                            "role" to role,
                            "className" to className,
                            "board" to board,
                            "platform" to "android",
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } else {
                    ref.update(
                        mapOf(
                            "token" to token.take(4096),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }.onFailure { err ->
                Log.w("GkcFCM", "Failed to save refreshed FCM token: ${err.message}")
            }
        }
    }

    override fun onMessageReceived(remoteMessage: RemoteMessage) {
        super.onMessageReceived(remoteMessage)
        val data = remoteMessage.data
        val title = remoteMessage.notification?.title ?: data["title"] ?: "GKC Pariwar"
        val body = remoteMessage.notification?.body ?: data["body"] ?: data["message"] ?: return
        val category = data["category"] ?: "INFO"
        val targetRoute = data["targetRoute"] ?: GkcNotificationHelper.routeForCategory(category)
        val relatedId = data["relatedId"].orEmpty()
        val dedupKey = remoteMessage.messageId ?: data["dedupKey"] ?: "${relatedId}_${title}"

        GkcNotificationHelper.showSystemNotification(
            context = applicationContext,
            dedupKey = dedupKey,
            title = title,
            body = body,
            category = category,
            targetRoute = targetRoute,
            relatedId = relatedId
        )
    }
}
